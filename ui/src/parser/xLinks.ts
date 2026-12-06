/**
 * X 帖子链接、帖子编号，以及公开嵌入接口要用的 token。
 * token 与嵌入页里的 JavaScript 一致：`(Number(id) / 1e15 * Math.PI).toString(36)`，
 * 再去掉 `0` 和小数点。小数部分按 V8 的 DoubleToRadixString 舍入。
 */

const DIGITS = "0123456789abcdefghijklmnopqrstuvwxyz";
const STATUS_ID = /\/status(?:es)?\/(\d{1,25})(?!\d)/;
const HOSTS = new Set([
  "x.com",
  "www.x.com",
  "mobile.x.com",
  "twitter.com",
  "www.twitter.com",
  "mobile.twitter.com",
  "t.co",
  "fxtwitter.com",
  "www.fxtwitter.com",
  "vxtwitter.com",
  "www.vxtwitter.com",
  "fixupx.com",
  "www.fixupx.com",
  "fixvx.com",
  "www.fixvx.com",
]);

export const X_USER_AGENT =
  "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
export const X_REFERER = "https://x.com/";

export function xHost(url: string): string | undefined {
  try {
    return new URL(url).host.toLowerCase();
  } catch {
    return undefined;
  }
}

export function isXHost(url: string): boolean {
  const host = xHost(url);
  return host !== undefined && HOSTS.has(host);
}

export function isXShortLink(url: string): boolean {
  return xHost(url) === "t.co";
}

export function xStatusId(url: string): string | undefined {
  return STATUS_ID.exec(url)?.[1];
}

export function xToken(id: string): string {
  return toString36((Number(id) / 1e15) * Math.PI).replace(/(0+|\.)/g, "");
}

export function xSyndicationUrl(id: string): string {
  return `https://cdn.syndication.twimg.com/tweet-result?id=${id}&lang=en&token=${xToken(id)}`;
}

/** 先走 X 自己的公开嵌入接口，失败再试两个不需要登录的镜像。 */
export function xEndpoints(id: string): string[] {
  return [
    xSyndicationUrl(id),
    `https://api.fxtwitter.com/status/${id}`,
    `https://api.vxtwitter.com/status/${id}`,
  ];
}

/** 下载 video.twimg.com 时依次尝试的 Referer。null 表示不发送 Referer。 */
export const X_DOWNLOAD_REFERERS: (string | null)[] = [null, X_REFERER, "https://twitter.com/"];

/** Java Math.nextUp，供 toString36 与 Kotlin 的舍入对齐。 */
function nextUp(value: number): number {
  if (Number.isNaN(value) || value === Infinity) return value;
  if (value === -Infinity) return -Number.MAX_VALUE;
  if (value === 0) return Number.MIN_VALUE;
  const buffer = new ArrayBuffer(8);
  const floats = new Float64Array(buffer);
  const bits = new BigUint64Array(buffer);
  floats[0] = value;
  bits[0] = value > 0 ? bits[0] + 1n : bits[0] - 1n;
  return floats[0];
}

export function toString36(value: number): string {
  if (value === 0) return "0";
  const negative = value < 0;
  let number = negative ? -value : value;
  let integer = Math.floor(number);
  let fraction = number - integer;
  const buffer = new Array<string>(2200);
  const midpoint = buffer.length / 2;
  let integerCursor = midpoint;
  let fractionCursor = midpoint;
  let delta = 0.5 * (nextUp(number) - number);
  delta = Math.max(nextUp(0), delta);
  if (fraction >= delta) {
    buffer[fractionCursor++] = ".";
    while (true) {
      fraction *= 36;
      delta *= 36;
      let digit = Math.trunc(fraction);
      if (digit < 0) digit = 0;
      if (digit > 35) digit = 35;
      buffer[fractionCursor++] = DIGITS[digit]!;
      fraction -= digit;
      if (fraction > 0.5 || (fraction === 0.5 && (digit & 1) !== 0)) {
        if (fraction + delta > 1) {
          while (true) {
            fractionCursor--;
            if (fractionCursor === midpoint) {
              integer += 1;
              break;
            }
            const current = DIGITS.indexOf(buffer[fractionCursor]!);
            if (current + 1 < 36) {
              buffer[fractionCursor++] = DIGITS[current + 1]!;
              break;
            }
          }
          break;
        }
      }
      if (fraction < delta) break;
    }
  }
  while (true) {
    const remainder = integer % 36;
    buffer[--integerCursor] = DIGITS[remainder]!;
    integer = (integer - remainder) / 36;
    if (integer <= 0) break;
  }
  if (negative) buffer[--integerCursor] = "-";
  return buffer.slice(integerCursor, fractionCursor).join("");
}
