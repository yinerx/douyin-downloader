import { ParseError } from "./parseError";
import { isXShortLink, X_USER_AGENT, xEndpoints, xStatusId } from "./xLinks";
import { parseXPost, type XPost } from "./xPost";

export interface HttpGetResult {
  status: number;
  body: string;
  finalUrl: string;
}

export type HttpGet = (url: string, acceptJson: boolean) => Promise<HttpGetResult>;

/**
 * 公开帖子不登录。先请求 X 的嵌入接口，被限流或失败时再试 fxtwitter、vxtwitter。
 * 帖子已删除、受保护，或确实没有视频时不再换接口。
 */
export async function fetchXPost(pageUrl: string, get: HttpGet): Promise<XPost> {
  const id = await resolveStatusId(pageUrl, get);
  const endpoints = xEndpoints(id);
  let sawPost = false;
  let rateLimited = false;
  let fallback: Error | undefined;
  for (const endpoint of endpoints) {
    try {
      const response = await get(endpoint, true);
      if (response.status === 429) {
        rateLimited = true;
        continue;
      }
      if (response.status >= 500) {
        fallback = new ParseError("X 暂时没有响应，请稍后再试。", false);
        continue;
      }
      const post = parseXPost(response.body, response.status);
      sawPost = true;
      return post;
    } catch (error) {
      if (error instanceof ParseError && error.definitive && !sawPost) throw error;
      fallback = error instanceof Error ? error : new Error(String(error));
    }
  }
  if (sawPost) throw new ParseError("这条帖子的视频地址都无法使用。", false);
  if (rateLimited && fallback === undefined) throw new ParseError("访问 X 太频繁，请稍后再试。");
  throw fallback ?? new ParseError("连接 X 失败，请检查网络后重试。");
}

async function resolveStatusId(pageUrl: string, get: HttpGet): Promise<string> {
  const direct = xStatusId(pageUrl);
  if (direct) return direct;
  if (!isXShortLink(pageUrl)) {
    throw new ParseError("这不是一条 X 帖子链接。请打开具体的帖子再分享。");
  }
  const response = await get(pageUrl, false);
  const id = xStatusId(response.finalUrl);
  if (id) return id;
  if (response.status < 200 || response.status >= 300) {
    throw new ParseError(`短链接打不开（HTTP ${response.status}）。请换一条分享链接。`);
  }
  throw new ParseError("短链接没有指向一条 X 帖子。");
}

/** Android 上由 NSH 的 HttpURLConnection 发出。能力开启时重定向由 NSH 自己跟随。 */
export const liveGet: HttpGet = async (url, acceptJson) => {
  const headers: Record<string, string> = { "User-Agent": X_USER_AGENT };
  if (acceptJson) headers.Accept = "application/json";
  const response = await fetch(url, { headers });
  return { status: response.status, body: await response.text(), finalUrl: response.url || url };
};
