import http from "node:http";

const PORT = Number(process.env.PORT || 8080);
const MYZMANIM_USER = (process.env.MYZMANIM_USER || "").trim();
const MYZMANIM_KEY = (process.env.MYZMANIM_KEY || "").trim();
const ALLOWED_ORIGIN = (process.env.ALLOWED_ORIGIN || "").trim();
const UPSTREAM_BASE = "https://api.myzmanim.com/engine1.json.aspx";

const locationCache = new Map();
const ISO_DATE_RE = /^\d{4}-\d{2}-\d{2}$/;
const POSTAL_RE = /^[A-Za-z0-9\s\-]{2,16}$/;

function jsonResponse(res, statusCode, payload, originHeader) {
  const headers = {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "private, max-age=1800",
    "X-Content-Type-Options": "nosniff",
  };
  if (ALLOWED_ORIGIN && originHeader === ALLOWED_ORIGIN) {
    headers["Access-Control-Allow-Origin"] = ALLOWED_ORIGIN;
    headers["Vary"] = "Origin";
  }
  res.writeHead(statusCode, headers);
  res.end(JSON.stringify(payload));
}

async function postMyZmanim(endpoint, fields) {
  const body = new URLSearchParams({
    User: MYZMANIM_USER,
    Key: MYZMANIM_KEY,
    Coding: "NODE",
    ...fields,
  });

  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 10_000);
  try {
    const upstream = await fetch(`${UPSTREAM_BASE}/${endpoint}`, {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded",
        Accept: "application/json",
      },
      body: body.toString(),
      signal: controller.signal,
    });
    if (!upstream.ok) {
      throw new Error(`Upstream HTTP ${upstream.status}`);
    }
    return await upstream.json();
  } finally {
    clearTimeout(timeout);
  }
}

const server = http.createServer(async (req, res) => {
  const origin = req.headers.origin;
  let reqUrl;
  try {
    reqUrl = new URL(req.url || "/", "http://localhost");
  } catch {
    return jsonResponse(res, 400, { ErrMsg: "Malformed request URL" }, origin);
  }

  if (req.method === "GET" && reqUrl.pathname === "/health") {
    return jsonResponse(res, 200, { ok: true, configured: Boolean(MYZMANIM_USER && MYZMANIM_KEY) }, origin);
  }

  if (req.method !== "GET" || reqUrl.pathname !== "/api/zmanim") {
    return jsonResponse(res, 404, { ErrMsg: "Not found" }, origin);
  }

  if (!MYZMANIM_USER || !MYZMANIM_KEY) {
    return jsonResponse(
      res,
      503,
      { ErrMsg: "Proxy server missing MYZMANIM_USER or MYZMANIM_KEY environment variables" },
      origin
    );
  }

  const date = (reqUrl.searchParams.get("date") || "").trim();
  const postal = (reqUrl.searchParams.get("postal") || "").trim();
  const latStr = (reqUrl.searchParams.get("lat") || "").trim();
  const lonStr = (reqUrl.searchParams.get("lon") || "").trim();

  if (!ISO_DATE_RE.test(date)) {
    return jsonResponse(res, 400, { ErrMsg: "Invalid or missing date (expected YYYY-MM-DD)" }, origin);
  }

  let cacheKey = "";
  let usePostal = false;
  let lat = 0;
  let lon = 0;

  if (postal) {
    if (!POSTAL_RE.test(postal)) {
      return jsonResponse(res, 400, { ErrMsg: "Invalid postal query format" }, origin);
    }
    usePostal = true;
    cacheKey = `postal:${postal.toLowerCase()}`;
  } else {
    lat = Number(latStr);
    lon = Number(lonStr);
    if (!latStr || !lonStr || !Number.isFinite(lat) || !Number.isFinite(lon) || lat < -90 || lat > 90 || lon < -180 || lon > 180) {
      return jsonResponse(res, 400, { ErrMsg: "Provide valid lat/lon or postal query" }, origin);
    }
    cacheKey = `gps:${lat.toFixed(3)},${lon.toFixed(3)}`;
  }

  try {
    let locationId = locationCache.get(cacheKey);
    if (!locationId) {
      const searchData = usePostal
        ? await postMyZmanim("searchPostal", { Query: postal })
        : await postMyZmanim("searchGps", { Latitude: String(lat), Longitude: String(lon) });

      if (searchData.ErrMsg || !searchData.LocationID) {
        return jsonResponse(res, 502, { ErrMsg: searchData.ErrMsg || "Location lookup failed" }, origin);
      }
      locationId = String(searchData.LocationID);
      if (locationCache.size > 500) locationCache.clear();
      locationCache.set(cacheKey, locationId);
    }

    const dayData = await postMyZmanim("getDay", {
      Language: "en",
      LocationID: locationId,
      InputDate: date,
    });

    if (dayData.ErrMsg) {
      return jsonResponse(res, 502, { ErrMsg: dayData.ErrMsg }, origin);
    }

    return jsonResponse(
      res,
      200,
      {
        ErrMsg: null,
        LocationID: locationId,
        Time: dayData.Time || null,
        Place: dayData.Place || null,
        Zman: dayData.Zman || null,
      },
      origin
    );
  } catch {
    return jsonResponse(res, 502, { ErrMsg: "Unable to reach MyZmanim service" }, origin);
  }
});

server.listen(PORT, () => {
  console.log(`Shachar MyZmanim proxy listening on port ${PORT}`);
});
