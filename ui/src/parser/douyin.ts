import { ParseError } from "./parseError";

export const DOUYIN_USER_AGENT =
  "Mozilla/5.0 (Linux; Android 13; 2201123C) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.6099.193 Mobile Safari/537.36";
export const DOUYIN_REFERER = "https://m.douyin.com/";

const PATH_ID = /\/(?:share\/)?(?:video|note|slides)\/(\d{10,})/;
const QUERY_ID = /[?&](?:modal_id|aweme_id|item_ids?)=(\d{10,})/;
const NOTE = /\/(?:share\/)?(?:note|slides)\/\d/;
const VIDEO_URI = /^[A-Za-z0-9]{8,}$/;
const VIDEO_ID_PARAM = /[?&]video_id=([A-Za-z0-9]{8,})/;

export function awemeIdFromUrl(url: string): string | undefined {
  return PATH_ID.exec(url)?.[1] ?? QUERY_ID.exec(url)?.[1];
}

export function prefersDouyinNote(url: string): boolean {
  return NOTE.test(url);
}

/** WebView 打开的手机分享页。短链本身没有作品编号，先打开短链，等跳转后再注入脚本。 */
export function douyinWebUrl(url: string): string {
  const id = awemeIdFromUrl(url);
  if (!id) return url;
  const kind = prefersDouyinNote(url) ? "note" : "video";
  return `https://m.douyin.com/share/${kind}/${id}/`;
}

/**
 * 页面加载后轮询 window._ROUTER_DATA。数据里出现目标作品，并且有 play_addr
 * 或非空 images 时，把整份 JSON 经 window.nsh.postMessage 交回应用。
 * 对应 Kotlin 的 routerReadyScript，只是结果走 postMessage，而不是 evaluateJavascript 的返回值。
 */
export function douyinProbeScript(awemeId: string): string {
  if (!/^\d+$/.test(awemeId)) throw new Error("aweme id");
  return `(function(){
  if (window.__nshDouyinProbe) return;
  window.__nshDouyinProbe = setInterval(function(){
    try {
      var root = window._ROUTER_DATA;
      if (!root) return;
      var s = JSON.stringify(root);
      if (s.indexOf("${awemeId}") < 0) return;
      if (s.indexOf("\\"play_addr\\"") >= 0) {
        clearInterval(window.__nshDouyinProbe);
        window.nsh.postMessage(s);
        return;
      }
      var stack = [root], seen = 0;
      while (stack.length && seen < 200000) {
        var o = stack.pop(); seen++;
        if (!o || typeof o !== "object") continue;
        if (String(o.aweme_id) === "${awemeId}") {
          if (Array.isArray(o.images) && o.images.length > 0) {
            clearInterval(window.__nshDouyinProbe);
            window.nsh.postMessage(s);
            return;
          }
          var info = o.image_post_info;
          if (info && Array.isArray(info.images) && info.images.length > 0) {
            clearInterval(window.__nshDouyinProbe);
            window.nsh.postMessage(s);
            return;
          }
        }
        for (var k in o) {
          var v = o[k];
          if (v && typeof v === "object") stack.push(v);
        }
      }
    } catch (e) {}
  }, 400);
})();`;
}

export interface DouyinMedia {
  awemeId: string;
  title: string;
  author: string;
  kind: "video" | "image";
  urls: string[];
}

type Json = null | boolean | number | string | Json[] | { [key: string]: Json };

function isObject(value: Json | undefined): value is { [key: string]: Json } {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function text(obj: { [key: string]: Json }, key: string): string | undefined {
  const value = obj[key];
  if (typeof value === "string" && value !== "" && value !== "null") return value;
  if (typeof value === "number" && Number.isFinite(value)) return String(Math.trunc(value));
  return undefined;
}

function urlList(obj: { [key: string]: Json }, key = "url_list"): string[] {
  const value = obj[key];
  if (!Array.isArray(value)) return [];
  return value.filter((item): item is string => typeof item === "string" && item.startsWith("http"));
}

/** 由 video.play_addr.uri 拼出无水印播放地址。路径必须是 /aweme/v1/play/，不能是 playwm。 */
export function noWatermarkUrls(videoUri: string, watermarkedUrl?: string): string[] {
  if (!VIDEO_URI.test(videoUri)) throw new ParseError("播放编号格式异常，无法拼出无水印地址。");
  const built = [
    `https://aweme.snssdk.com/aweme/v1/play/?video_id=${videoUri}&ratio=1080p&line=0`,
    `https://aweme.snssdk.com/aweme/v1/play/?video_id=${videoUri}&ratio=720p&line=0`,
    `https://aweme.snssdk.com/aweme/v1/play/?video_id=${videoUri}&ratio=default&line=0&watermark=0&improve_bitrate=1`,
  ];
  const fromPage = watermarkedUrl?.includes("playwm")
    ? watermarkedUrl.replaceAll("playwm", "play")
    : undefined;
  const extra =
    fromPage && fromPage.startsWith("https://") && !fromPage.includes("playwm") && fromPage !== watermarkedUrl
      ? [fromPage]
      : [];
  return [...new Set([...built, ...extra])];
}

function videoIdOf(url: string): string | undefined {
  return VIDEO_ID_PARAM.exec(url)?.[1];
}

interface Hit {
  awemeId: string;
  title: string;
  author: string;
  videoUri?: string;
  watermarkedUrl?: string;
  images: string[];
}

function consider(obj: { [key: string]: Json }): Hit | undefined {
  const awemeId = text(obj, "aweme_id");
  if (!awemeId) return undefined;
  const video = isObject(obj.video) ? obj.video : undefined;
  const play = video && isObject(video.play_addr) ? video.play_addr : undefined;
  const urls = play ? urlList(play) : [];
  const uri =
    (play ? text(play, "uri") : undefined)?.match(VIDEO_URI)?.[0] ??
    urls.map(videoIdOf).find((id): id is string => id !== undefined);
  const authorObject = isObject(obj.author) ? obj.author : undefined;
  const images = imageUrls(obj);
  return {
    awemeId,
    title: (text(obj, "desc") ?? "").trim(),
    author: (authorObject ? text(authorObject, "nickname") ?? "" : "").trim(),
    videoUri: uri,
    watermarkedUrl: urls.find((url) => url.startsWith("https://")),
    images,
  };
}

function imageUrls(obj: { [key: string]: Json }): string[] {
  const direct = obj.images;
  const nested =
    isObject(obj.image_post_info) && Array.isArray(obj.image_post_info.images)
      ? obj.image_post_info.images
      : undefined;
  const items = Array.isArray(direct) && direct.length > 0 ? direct : nested ?? [];
  const urls: string[] = [];
  for (const item of items) {
    if (!isObject(item)) continue;
    const display = isObject(item.display_image) ? item.display_image : item;
    for (const url of [...urlList(display), ...urlList(display, "download_url_list")]) {
      const secure = url.startsWith("http://") ? `https://${url.slice("http://".length)}` : url;
      if (secure.startsWith("https://") && !secure.split("?")[0]!.toLowerCase().includes("playwm")) {
        urls.push(secure);
      }
    }
  }
  return [...new Set(urls)];
}

function walk(value: Json, hits: Hit[], seen: { n: number }) {
  if (seen.n > 200000) return;
  if (Array.isArray(value)) {
    for (const item of value) walk(item, hits, seen);
    return;
  }
  if (!isObject(value)) return;
  seen.n += 1;
  const hit = consider(value);
  if (hit) hits.push(hit);
  for (const child of Object.values(value)) walk(child, hits, seen);
}

/** 从 WebView postMessage 交回的 _ROUTER_DATA 里取出目标作品的视频或图片地址。 */
export function parseDouyinRouter(json: string, awemeId: string): DouyinMedia {
  let root: Json;
  try {
    root = JSON.parse(json) as Json;
  } catch {
    throw new ParseError("抖音页面没有返回可识别的作品数据。");
  }
  const hits: Hit[] = [];
  walk(root, hits, { n: 0 });
  const mine = hits.filter((hit) => hit.awemeId === awemeId);
  const chosen =
    mine.find((hit) => hit.images.length > 0 && hit.videoUri === undefined) ??
    mine.find((hit) => hit.videoUri) ??
    mine.find((hit) => hit.images.length > 0);
  if (!chosen) throw new ParseError("页面里没有找到这个作品。作品可能已删除、设为私密，或抖音改了页面。");
  if (chosen.videoUri) {
    return {
      awemeId,
      title: chosen.title || "抖音视频",
      author: chosen.author,
      kind: "video",
      urls: noWatermarkUrls(chosen.videoUri, chosen.watermarkedUrl),
    };
  }
  if (chosen.images.length > 0) {
    return {
      awemeId,
      title: chosen.title || "抖音图文",
      author: chosen.author,
      kind: "image",
      urls: chosen.images,
    };
  }
  throw new ParseError("没有找到播放地址。抖音可能改了字段，需要更新解析模块。");
}

const ROUTER_MARKER = "window._ROUTER_DATA";

/** 从分享页 HTML 里切出 window._ROUTER_DATA 的 JSON 对象。 */
export function routerJsonFromHtml(html: string): string | undefined {
  const markerAt = html.indexOf(ROUTER_MARKER);
  if (markerAt < 0) return undefined;
  const start = html.indexOf("{", markerAt);
  if (start < 0) return undefined;
  return sliceObject(html, start);
}

export function sliceObject(text: string, start: number): string | undefined {
  if (text[start] !== "{") return undefined;
  let depth = 0;
  let inString = false;
  let escaped = false;
  for (let index = start; index < text.length; index++) {
    const char = text[index]!;
    if (inString) {
      if (escaped) escaped = false;
      else if (char === "\\") escaped = true;
      else if (char === '"') inString = false;
      continue;
    }
    if (char === '"') inString = true;
    else if (char === "{") depth += 1;
    else if (char === "}") {
      depth -= 1;
      if (depth === 0) return text.slice(start, index + 1);
    }
  }
  return undefined;
}
