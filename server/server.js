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

app.get("/search", (_req, res) => {
  res.type("html").send(`<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="theme-color" content="#080910"><title>NOVIX Search</title><style>
  *{box-sizing:border-box}body{margin:0;background:#080910;color:#f5f4ff;font:16px Arial,sans-serif;padding:28px 18px}
  main{max-width:760px;margin:auto}.brand{font-weight:900;letter-spacing:5px;font-size:28px;background:linear-gradient(90deg,#b36bff,#477bff,#42d8e8);color:transparent;background-clip:text}
  form{display:flex;gap:8px;margin:22px 0}input{flex:1;min-width:0;background:#141522;color:white;border:1px solid #39364e;border-radius:14px;padding:14px;font-size:16px}
  button{background:#7955e8;color:white;border:0;border-radius:12px;padding:0 18px;font-weight:700}
  .hint,.empty{color:#9998ad;font-size:13px}.result{display:block;color:inherit;text-decoration:none;background:#141522;border:1px solid #29283a;border-radius:15px;padding:17px;margin:12px 0}
  .url{color:#55cdd5;font-size:12px;overflow-wrap:anywhere}.result h2{color:#bda8ff;font-size:19px;margin:8px 0}.result p{color:#b6b4c6;line-height:1.5;margin:0}
  </style></head><body><main><div class="brand">NOVIX SEARCH</div><div class="hint">Search published websites made with Wevix.</div>
  <form id="form"><input id="q" aria-label="Search" placeholder="Search Wevix websites…" autocomplete="off"><button>Search</button></form>
  <div id="status" class="empty">Loading search…</div><section id="results"></section></main>
  <script>
  const q=document.getElementById('q'),status=document.getElementById('status'),results=document.getElementById('results');
  q.value=new URLSearchParams(location.search).get('q')||'';
  document.getElementById('form').addEventListener('submit',e=>{e.preventDefault();location.href='/search?q='+encodeURIComponent(q.value)});
  async function run(){if(!q.value.trim()){status.textContent='Enter a search to find published Wevix websites.';return}
  try{const r=await fetch('/api/search?q='+encodeURIComponent(q.value));const d=await r.json();if(!r.ok)throw Error(d.error||'Search is unavailable');
  results.innerHTML='';status.textContent=d.results.length?d.results.length+' result(s)':'No Wevix websites found for this search.';
  for(const item of d.results){const a=document.createElement('a');a.className='result';a.href='/site/'+encodeURIComponent(item.slug);
  const u=document.createElement('div');u.className='url';u.textContent=item.url;
  const h=document.createElement('h2');h.textContent=item.title;const p=document.createElement('p');p.textContent=item.snippet||'Published with Wevix';
  a.append(u,h,p);results.append(a)}}catch(e){status.textContent=e.message}}
  run();
  </script></body></html>`);
});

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
