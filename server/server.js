import express from "express";
import fs from "node:fs/promises";
import path from "node:path";
import crypto from "node:crypto";

const app = express();
const PORT = process.env.PORT || 3000;
const DATA_DIR = process.env.DATA_DIR || "";
const SITES_DIR = DATA_DIR ? path.join(DATA_DIR, "sites") : "";
const INDEX_FILE = DATA_DIR ? path.join(DATA_DIR, "search-index.json") : "";
const PUBLISH_TOKEN = process.env.WEVIX_PUBLISH_TOKEN || "";

app.disable("x-powered-by");
app.use(express.json({ limit: "6mb" }));

function safeSlug(value) {
  return String(value || "").toLowerCase().normalize("NFKD")
    .replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "").slice(0, 48);
}
function plainText(html) {
  return String(html).replace(/<script[\s\S]*?<\/script>/gi, " ")
    .replace(/<style[\s\S]*?<\/style>/gi, " ")
    .replace(/<[^>]+>/g, " ").replace(/&nbsp;/gi, " ")
    .replace(/&amp;/gi, "&").replace(/\s+/g, " ").trim().slice(0, 12000);
}
async function readIndex() {
  try { return JSON.parse(await fs.readFile(INDEX_FILE, "utf8")); }
  catch { return []; }
}
app.get("/healthz", (_req, res) => res.json({ ok: true, service: "NOVIX Wevix", version: 1 }));
app.get("/api/search", async (req, res) => {
  const q = String(req.query.q || "").trim().toLowerCase().slice(0, 120);
  if (!q) return res.json({ query: "", results: [] });
  if (!INDEX_FILE) return res.status(503).json({ error: "Search index storage is not configured yet." });
  const terms = q.split(/\s+/).filter(Boolean);
  const index = await readIndex();
  const results = index.map(site => {
    const haystack = (site.title + " " + site.description + " " + site.text).toLowerCase();
    const matches = terms.filter(term => haystack.includes(term)).length;
    return { ...site, score: matches };
  }).filter(site => site.score > 0)
    .sort((a,b) => b.score - a.score || b.updatedAt - a.updatedAt)
    .slice(0, 30)
    .map(({text, score, ...site}) => ({...site, snippet: site.description || text.slice(0, 180)}));
  res.json({ query: q, results });
});
app.post("/api/publish", async (req, res) => {
  if (!DATA_DIR || !SITES_DIR || !INDEX_FILE) {
    return res.status(503).json({ error: "Persistent storage is not connected. Ask the account owner to attach a persistent disk mounted at /var/data and set DATA_DIR=/var/data." });
  }
  if (!PUBLISH_TOKEN) return res.status(503).json({ error: "Publishing is not configured yet. The account owner must set WEVIX_PUBLISH_TOKEN in the hosting dashboard." });
  const supplied = String(req.get("x-wevix-publish-token") || "");
  const a = Buffer.from(supplied), b = Buffer.from(PUBLISH_TOKEN);
  if (a.length !== b.length || !crypto.timingSafeEqual(a,b)) return res.status(401).json({ error: "Publishing key was not accepted." });
  const title = String(req.body?.title || "").trim().slice(0, 100);
  const description = String(req.body?.description || "").trim().slice(0, 300);
  const html = String(req.body?.html || "");
  let slug = safeSlug(req.body?.slug || title);
  if (!title || !slug || !html || html.length > 5 * 1024 * 1024) {
    return res.status(400).json({ error: "A title, valid site name, and HTML under 5 MB are required." });
  }
  try {
    await fs.mkdir(SITES_DIR, {recursive:true});
    const index = await readIndex();
    if (index.some(site => site.slug === slug)) slug += "-" + crypto.randomBytes(3).toString("hex");
    await fs.writeFile(path.join(SITES_DIR, slug + ".html"), html, "utf8");
    const entry = { slug, title, description, text: plainText(html), url: "https://" + req.get("host") + "/site/" + slug, updatedAt: Date.now() };
    index.unshift(entry);
    await fs.writeFile(INDEX_FILE, JSON.stringify(index.slice(0, 10000)), "utf8");
    res.status(201).json({ ok:true, ...entry, address:"www://" + slug + ".wevix" });
  } catch (error) {
    res.status(500).json({ error: "Could not save this website: " + error.message });
  }
});
app.get("/site/:slug", async (req, res) => {
  if (!SITES_DIR) return res.status(503).send("Wevix storage is not configured.");
  const slug = safeSlug(req.params.slug);
  if (!slug) return res.status(404).send("Not found");
  try {
    const file = path.join(SITES_DIR, slug + ".html");
    const html = await fs.readFile(file, "utf8");
    res.set("Content-Type", "text/html; charset=utf-8");
    res.set("X-Content-Type-Options", "nosniff");
    res.send(html);
  } catch { res.status(404).send("Wevix website not found."); }
});
app.get("/", (_req,res) => res.type("text").send("NOVIX Wevix publishing and search API"));
app.listen(PORT, "0.0.0.0", () => console.log("NOVIX Wevix server listening on " + PORT));
