import { ParseError } from "./parseError";
import { isXHost } from "./xLinks";

export type PlatformName = "douyin" | "x";

export interface SharedLink {
  platform: PlatformName;
  url: string;
}

const HTTP_URL = /https?:\/\/[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+/gi;
const BARE_SHORT = /(?<![A-Za-z0-9./])v\.douyin\.com\/[A-Za-z0-9_\-]+\/?/gi;
const BARE_X =
  /(?<![A-Za-z0-9./])(?:(?:www|mobile)\.)?(?:x\.com|twitter\.com|fxtwitter\.com|vxtwitter\.com|fixupx\.com|fixvx\.com)\/[A-Za-z0-9_]+\/status\/\d+/gi;
const TRAILING = new Set([")", "]", "}", ">", "，", "。", "！", "？", "、", "】", "）", "」", ",", ".", ";", ":", "!", "?"]);

const DOUYIN_HOSTS = new Set([
  "v.douyin.com",
  "www.douyin.com",
  "douyin.com",
  "m.douyin.com",
  "www.iesdouyin.com",
  "iesdouyin.com",
]);

export function isDouyinHost(url: string): boolean {
  try {
    return DOUYIN_HOSTS.has(new URL(url).host.toLowerCase());
  } catch {
    return false;
  }
}

/** 从分享文案里取出第一条抖音或 X 链接。 */
export function extractShareLink(text: string): SharedLink {
  const raw = text.trim();
  if (raw === "") {
    throw new ParseError("没有内容。请粘贴抖音或 X 的分享链接，或从应用里点分享。");
  }
  const found = [...raw.matchAll(HTTP_URL)].map((match) => clean(match[0])).filter((url) => url !== "");
  const supported = found.map(linkOf).filter((link): link is SharedLink => link !== undefined);
  if (supported.length > 0) return supported[0]!;
  const bareShort = BARE_SHORT.exec(raw)?.[0];
  BARE_SHORT.lastIndex = 0;
  if (bareShort) return { platform: "douyin", url: clean(`https://${bareShort}`) };
  const bareX = BARE_X.exec(raw)?.[0];
  BARE_X.lastIndex = 0;
  if (bareX) return { platform: "x", url: clean(`https://${bareX}`) };
  if (found.length === 0) throw new ParseError("没有找到链接。请确认文案里包含抖音或 X 的地址。");
  throw new ParseError("找到了链接，但不是抖音或 X 的地址。");
}

function linkOf(url: string): SharedLink | undefined {
  if (isDouyinHost(url)) return { platform: "douyin", url };
  if (isXHost(url)) return { platform: "x", url };
  return undefined;
}

function clean(url: string): string {
  let value = url.trim();
  while (value.length > 0 && TRAILING.has(value[value.length - 1]!)) {
    if (value.endsWith(")") && count(value, "(") >= count(value, ")")) break;
    value = value.slice(0, -1);
  }
  return value;
}

function count(value: string, char: string): number {
  return [...value].filter((item) => item === char).length;
}
