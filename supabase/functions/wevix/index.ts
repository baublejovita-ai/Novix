import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
};

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { ...cors, "Content-Type": "application/json; charset=utf-8" },
  });

const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const admin = createClient(supabaseUrl, serviceKey, {
  auth: { persistSession: false, autoRefreshToken: false },
});

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });

  const url = new URL(req.url);
  const action = url.searchParams.get("action") ?? "search";

  try {
    if (req.method === "GET" && action === "search") {
      const q = (url.searchParams.get("q") ?? "").trim().slice(0, 120);
      if (!q) return json({ results: [] });
      const pattern = `%${q.replace(/[,%_]/g, " ")}%`;
      const { data, error } = await admin
        .from("wevix_sites")
        .select("slug,title,description,created_at")
        .eq("published", true)
        .or(`title.ilike.${pattern},description.ilike.${pattern},slug.ilike.${pattern}`)
        .order("created_at", { ascending: false })
        .limit(30);
      if (error) throw error;
      const results = data ?? [];
      const safe = (value: string) => value.replace(/[&<>"']/g, (ch) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[ch] ?? ch));
      let cards = "";
      for (const site of results) {
        const siteUrl = supabaseUrl + "/functions/v1/wevix?action=site&slug=" + encodeURIComponent(site.slug);
        cards += '<a class="result" href="' + siteUrl + '"><strong>' + safe(site.title) + '</strong><span>' + safe(site.description ?? "") + '</span><small>www://' + safe(site.slug) + '.wevix</small></a>';
      }
      const page = '<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><title>NOVIX Search</title><style>*{box-sizing:border-box}body{margin:0;background:#080910;color:#f7f5ff;font-family:Arial;padding:28px 18px}main{max-width:760px;margin:auto}.brand{font-size:25px;font-weight:800;letter-spacing:4px;margin:12px 0 24px;color:#bca5ff}form{display:flex;gap:8px;margin-bottom:24px}input{flex:1;min-width:0;background:#141522;border:1px solid #39394d;border-radius:14px;padding:14px;color:white;font-size:16px}button{background:#7651e8;color:white;border:0;border-radius:12px;padding:0 18px;font-weight:700}.result{display:block;text-decoration:none;color:#f7f5ff;background:#141522;border:1px solid #292a3c;border-radius:16px;padding:17px;margin:12px 0}.result strong{display:block;color:#bca5ff;font-size:18px;margin-bottom:8px}.result span{display:block;color:#b9b8c8;line-height:1.5}.result small{display:block;color:#48cbdc;margin-top:12px}.empty{color:#9999ac;padding:20px 2px}</style></head><body><main><div class="brand">N NOVIX SEARCH</div><form action="/functions/v1/wevix" method="get"><input type="hidden" name="action" value="search"><input name="q" value="' + safe(q) + '" placeholder="Search published Wevix websites"><button>Search</button></form>' + (cards || '<div class="empty">No published Wevix websites matched that search yet.</div>') + '</main></body></html>';
      return new Response(page, { headers: { ...cors, "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });
    }

    if (req.method === "GET" && action === "site") {
      const slug = (url.searchParams.get("slug") ?? "").toLowerCase();
      if (!/^[a-z0-9][a-z0-9-]{1,48}[a-z0-9]$/.test(slug)) {
        return new Response("Not found", { status: 404, headers: cors });
      }
      const { data: site, error: siteError } = await admin
        .from("wevix_sites")
        .select("object_path")
        .eq("slug", slug)
        .eq("published", true)
        .maybeSingle();
      if (siteError) throw siteError;
      if (!site) return new Response("Website not found", { status: 404, headers: cors });
      const { data: file, error: fileError } = await admin.storage
        .from("wevix-sites")
        .download(site.object_path);
      if (fileError || !file) return new Response("Website file not found", { status: 404, headers: cors });
      return new Response(file, {
        headers: {
          ...cors,
          "Content-Type": "text/html; charset=utf-8",
          "Cache-Control": "public, max-age=60",
          "X-Content-Type-Options": "nosniff",
          "Content-Security-Policy": "sandbox allow-scripts allow-forms allow-popups; default-src https: data: blob:; img-src https: data: blob:; style-src 'unsafe-inline' https:; script-src 'unsafe-inline' https:;"
        },
      });
    }

    if (req.method === "POST" && action === "publish") {
      const authorization = req.headers.get("Authorization") ?? "";
      const token = authorization.replace(/^Bearer\s+/i, "");
      if (!token || token === authorization) return json({ error: "Sign in before publishing." }, 401);

      const userClient = createClient(supabaseUrl, anonKey, {
        global: { headers: { Authorization: `Bearer ${token}` } },
        auth: { persistSession: false, autoRefreshToken: false },
      });
      const { data: authData, error: authError } = await userClient.auth.getUser();
      if (authError || !authData.user) return json({ error: "Your session is invalid. Sign in again." }, 401);

      const body = await req.json();
      const title = String(body.title ?? "").trim().slice(0, 100);
      const description = String(body.description ?? "").trim().slice(0, 500);
      const slug = String(body.slug ?? "").trim().toLowerCase();
      const html = String(body.html ?? "");
      if (!title || !html) return json({ error: "Website title and HTML are required." }, 400);
      if (!/^[a-z0-9][a-z0-9-]{1,48}[a-z0-9]$/.test(slug)) {
        return json({ error: "Use a 3–50 character slug with lowercase letters, numbers, and hyphens." }, 400);
      }
      if (new TextEncoder().encode(html).length > 5 * 1024 * 1024) {
        return json({ error: "HTML must be 5 MB or smaller." }, 413);
      }

      const { data: existing, error: lookupError } = await admin
        .from("wevix_sites").select("owner_id,object_path").eq("slug", slug).maybeSingle();
      if (lookupError) throw lookupError;
      if (existing && existing.owner_id !== authData.user.id) {
        return json({ error: "That website address is already taken." }, 409);
      }

      const objectPath = `${authData.user.id}/${slug}/index.html`;
      const { error: uploadError } = await admin.storage.from("wevix-sites").upload(
        objectPath, new Blob([html], { type: "text/html; charset=utf-8" }),
        { contentType: "text/html; charset=utf-8", upsert: true },
      );
      if (uploadError) throw uploadError;

      const { data: saved, error: saveError } = await admin.from("wevix_sites").upsert({
        owner_id: authData.user.id,
        slug,
        title,
        description,
        object_path: objectPath,
        published: true,
        updated_at: new Date().toISOString(),
      }, { onConflict: "slug" }).select("slug,title,description").single();
      if (saveError) throw saveError;
      return json({
        published: true,
        site: saved,
        url: `${supabaseUrl}/functions/v1/wevix?action=site&slug=${encodeURIComponent(slug)}`,
      }, 201);
    }

    return json({ error: "Unknown action." }, 404);
  } catch (error) {
    console.error("Wevix function error:", error);
    return json({ error: "The Wevix server could not complete the request." }, 500);
  }
});
