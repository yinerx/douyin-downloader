import { ParseError } from "./parseError";

export interface XVariant {
  url: string;
  contentType?: string;
  bitrate?: number;
}

export interface XVideo {
  index: number;
  kind: string;
  thumbnailUrl?: string;
  durationMs?: number;
  bitrate?: number;
  urls: string[];
}

export interface XPost {
  id: string;
  author: string;
  text: string;
  videos: XVideo[];
}

type Json = null | boolean | number | string | Json[] | { [key: string]: Json };

/** 从候选里挑出 MP4，按码率从高到低。跳过 m3u8。 */
export const XVariants = {
  ranked(variants: XVariant[]): XVariant[] {
    return variants.filter(isMp4).sort((left, right) => {
      const byBitrate = (right.bitrate ?? 0) - (left.bitrate ?? 0);
      if (byBitrate !== 0) return byBitrate;
      return pixels(right.url) - pixels(left.url);
    });
  },
  best(variants: XVariant[]): XVariant | undefined {
    return XVariants.ranked(variants)[0];
  },
};

function isMp4(variant: XVariant): boolean {
  const type = (variant.contentType ?? "").toLowerCase();
  const url = variant.url.toLowerCase();
  if (type.includes("mpegurl") || url.includes(".m3u8")) return false;
  if (!variant.url.startsWith("https://")) return false;
  return type === "video/mp4" || url.split("?")[0]!.endsWith(".mp4");
}

function pixels(url: string): number {
  const match = /(\d{2,5})x(\d{2,5})/.exec(url);
  if (!match) return 0;
  return Number(match[1]) * Number(match[2]);
}

function isObject(value: Json | undefined): value is { [key: string]: Json } {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function text(obj: { [key: string]: Json }, key: string): string | undefined {
  const value = obj[key];
  if (typeof value === "string" && value !== "" && value !== "null") return value;
  if (typeof value === "number" && Number.isFinite(value)) return String(value);
  return undefined;
}

function objects(obj: { [key: string]: Json }, key: string): { [key: string]: Json }[] {
  const value = obj[key];
  if (!Array.isArray(value)) return [];
  return value.filter(isObject);
}

function asNumber(obj: { [key: string]: Json }, key: string): number | undefined {
  const value = text(obj, key);
  if (value === undefined) return undefined;
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : undefined;
}

function unescape(value: string): string {
  return value
    .replaceAll("&amp;", "&")
    .replaceAll("&lt;", "<")
    .replaceAll("&gt;", ">")
    .replaceAll("&quot;", '"')
    .replaceAll("&#39;", "'");
}

function toVariant(item: { [key: string]: Json }): XVariant | undefined {
  const url = text(item, "url") ?? text(item, "src");
  if (!url) return undefined;
  const bitrate = asNumber(item, "bitrate");
  return {
    url,
    contentType: text(item, "content_type") ?? text(item, "contentType") ?? text(item, "type"),
    bitrate: bitrate === undefined ? undefined : Math.trunc(bitrate),
  };
}

function videoFromLoose(item: { [key: string]: Json }, kind: string): XVideo | undefined {
  const info = isObject(item.video_info) ? item.video_info : undefined;
  const raw = info ? objects(info, "variants") : [];
  const variants = (raw.length > 0 ? raw : objects(item, "variants"))
    .map(toVariant)
    .filter((variant): variant is XVariant => variant !== undefined);
  const ranked = XVariants.ranked(variants);
  let urls = ranked.map((variant) => variant.url);
  if (urls.length === 0) {
    const direct = text(item, "url") ?? text(item, "src");
    if (direct && direct.startsWith("https://") && direct.toLowerCase().split("?")[0]!.includes(".mp4")) {
      urls = [direct];
    }
  }
  if (urls.length === 0) return undefined;
  const duration =
    (info ? asNumber(info, "duration_millis") : undefined) ??
    asNumber(item, "durationMs") ??
    asNumber(item, "duration_millis") ??
    (() => {
      const seconds = asNumber(item, "duration");
      return seconds !== undefined && seconds > 0 ? Math.round(seconds * 1000) : undefined;
    })();
  return {
    index: 0,
    kind,
    thumbnailUrl: text(item, "media_url_https") ?? text(item, "thumbnail_url") ?? text(item, "poster"),
    durationMs: duration !== undefined && duration > 0 ? duration : undefined,
    bitrate: ranked[0]?.bitrate,
    urls,
  };
}

function videosFrom(items: { [key: string]: Json }[]): XVideo[] {
  const videos: XVideo[] = [];
  for (const item of items) {
    const type = text(item, "type")?.toLowerCase();
    if (type !== "video" && type !== "animated_gif" && type !== "gif") continue;
    const video = videoFromLoose(item, type === "video" ? "video" : "gif");
    if (video) videos.push(video);
  }
  return videos;
}

function numberVideos(videos: XVideo[]): XVideo[] {
  return videos.map((video, index) => ({ ...video, index: index + 1 }));
}

function tombstoneMessage(root: { [key: string]: Json }): string {
  const tombstone = isObject(root.tombstone) ? root.tombstone : undefined;
  const textObject = tombstone && isObject(tombstone.text) ? tombstone.text : undefined;
  const message = (textObject ? text(textObject, "text") ?? "" : "").toLowerCase();
  if (
    message.includes("log in") ||
    message.includes("logged in") ||
    message.includes("age-restricted") ||
    message.includes("sensitive")
  ) {
    return "这条内容需要登录 X 才能看，应用不支持登录。";
  }
  if (message.includes("protected") || message.includes("private") || message.includes("limits who can view")) {
    return "这是受保护的帖子，无法下载。";
  }
  if (message.includes("deleted") || message.includes("suspended") || message.includes("no longer available")) {
    return "这条帖子已删除或不存在。";
  }
  return "这条帖子已删除、设为私密，或无法查看。";
}

function parseSyndication(root: { [key: string]: Json }): XPost {
  const id = text(root, "id_str");
  if (!id) throw new ParseError("X 没有返回帖子编号。", false);
  const user = isObject(root.user) ? root.user : undefined;
  const author = (user ? text(user, "name") ?? text(user, "screen_name") : undefined) ?? "";
  const media = objects(root, "mediaDetails");
  let videos = videosFrom(media);
  if (videos.length === 0 && isObject(root.video)) {
    const loose = videoFromLoose(root.video, "video");
    videos = loose ? [loose] : [];
  }
  if (videos.length === 0) throw new ParseError("这条帖子没有视频。");
  return {
    id,
    author: unescape(author).trim(),
    text: unescape(text(root, "text") ?? "").trim(),
    videos: numberVideos(videos),
  };
}

function parseMirror(root: { [key: string]: Json }): XPost {
  const code = asNumber(root, "code") ?? 200;
  const message = text(root, "message") ?? "";
  const tweet = isObject(root.tweet) ? root.tweet : undefined;
  if (!tweet) {
    if (code === 401 || message.toLowerCase().includes("private")) {
      throw new ParseError("这是受保护的帖子，无法下载。");
    }
    const upper = message.toUpperCase();
    if (
      upper.includes("LOGIN") ||
      upper.includes("SENSITIVE") ||
      upper.includes("AGE_RESTRICTED") ||
      upper.includes("NSFW")
    ) {
      throw new ParseError("这条内容需要登录 X 才能看，应用不支持登录。");
    }
    if (code === 404 || upper.includes("NOT_FOUND")) throw new ParseError("这条帖子已删除或不存在。");
    if (code === 429 || upper.includes("RATE")) throw new ParseError("访问 X 太频繁，请稍后再试。");
    throw new ParseError("X 没有返回帖子数据。", false);
  }
  const id = text(tweet, "id");
  if (!id) throw new ParseError("X 没有返回帖子编号。", false);
  const authorObject = isObject(tweet.author) ? tweet.author : undefined;
  const author = (authorObject ? text(authorObject, "name") ?? text(authorObject, "screen_name") : undefined) ?? "";
  const media = isObject(tweet.media) ? tweet.media : undefined;
  const direct = media ? objects(media, "videos") : [];
  const videos = videosFrom(direct.length > 0 ? direct : media ? objects(media, "all") : []);
  if (videos.length === 0) throw new ParseError("这条帖子没有视频。");
  return {
    id,
    author: unescape(author).trim(),
    text: unescape(text(tweet, "text") ?? "").trim(),
    videos: numberVideos(videos),
  };
}

/** 解析 X 公开嵌入接口或 fxtwitter / vxtwitter 的 JSON。不收集被引用帖子里的媒体。 */
export function parseXPost(body: string, httpStatus = 200): XPost {
  if (httpStatus === 429) throw new ParseError("访问 X 太频繁，请稍后再试。");
  const trimmed = body.trim();
  if (trimmed === "" || trimmed === "{}") {
    const missing = httpStatus === 404;
    throw new ParseError(missing ? "这条帖子已删除或不存在。" : "X 没有返回帖子数据。", missing);
  }
  if (!trimmed.startsWith("{")) {
    if (httpStatus === 404) throw new ParseError("这条帖子已删除或不存在。");
    if (httpStatus === 401 || httpStatus === 403) {
      throw new ParseError("X 的接口拒绝了访问，请换个网络或稍后再试。", false);
    }
    throw new ParseError("X 返回了无法识别的内容。", false);
  }
  let root: Json;
  try {
    root = JSON.parse(trimmed) as Json;
  } catch {
    throw new ParseError("X 返回了无法识别的内容。", false);
  }
  if (!isObject(root)) throw new ParseError("X 返回了无法识别的内容。", false);
  if ("tweet" in root || (asNumber(root, "code") !== undefined && text(root, "__typename") === undefined)) {
    return parseMirror(root);
  }
  if (text(root, "__typename") === "TweetTombstone" || "tombstone" in root) {
    throw new ParseError(tombstoneMessage(root));
  }
  if (text(root, "__typename") === "Tweet" || "id_str" in root || "mediaDetails" in root) {
    return parseSyndication(root);
  }
  throw new ParseError("X 返回了无法识别的内容。", false);
}

/** 把下载 video.twimg.com 时拿到的状态码说成人话。这些失败都不是最终结论。 */
export function xMediaError(httpCodes: number[], network: boolean, notVideo: boolean): string {
  const codes = [...new Set(httpCodes)];
  if (codes.some((code) => code === 401)) return "这条视频需要登录 X 才能看，应用不支持登录。";
  if (codes.length > 0 && codes.every((code) => code === 403)) {
    return "X 的视频服务器拒绝了下载。请换个网络，或稍后再试。";
  }
  if (codes.length > 0 && codes.every((code) => code === 404)) return "视频文件已经不存在了。";
  if (codes.some((code) => code === 429)) return "访问 X 太频繁，请稍后再试。";
  if (notVideo) return "下载到的不是视频文件。播放接口可能已经变更。";
  if (network || codes.length === 0) return "下载视频时连不上 X 的服务器，请检查网络后再试。";
  return `下载视频时出了问题（HTTP ${codes.join("/")}），请稍后再试。`;
}
