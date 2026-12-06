import { host } from "nsh";
import { DOUYIN_REFERER, DOUYIN_USER_AGENT, type DouyinMedia } from "./parser/douyin";
import { X_DOWNLOAD_REFERERS, X_USER_AGENT } from "./parser/xLinks";
import type { XVideo } from "./parser/xPost";

export interface DownloadTarget {
  platform: "x" | "douyin";
  kind: "video" | "image" | "gif";
  fileName: string;
  urls: string[];
  title: string;
  author: string;
}

export function targetFromX(video: XVideo, author: string, title: string): DownloadTarget {
  return {
    platform: "x",
    kind: video.kind === "gif" ? "gif" : "video",
    fileName: `x-${video.index}.mp4`,
    urls: video.urls,
    title,
    author,
  };
}

export function targetFromDouyin(media: DouyinMedia): DownloadTarget {
  const extension = media.kind === "image" ? "jpg" : "mp4";
  return {
    platform: "douyin",
    kind: media.kind,
    fileName: `douyin-${media.awemeId}.${extension}`,
    urls: media.urls,
    title: media.title,
    author: media.author,
  };
}

export function galleryKind(target: DownloadTarget): string {
  const album = target.platform === "x" ? "x" : "douyin";
  return `${album}-${target.kind === "image" ? "image" : "video"}`;
}

/**
 * 按平台的 Referer 顺序把文件交给宿主下载。NSH 的 writeFile 单次最多 8 MiB 且不能追加，
 * 所以视频流只在 Kotlin 里写到缓存文件，进度用 download.progress 事件送回来。
 */
function watchDownload(): {
  done: Promise<{ path: string }>;
  arm(id: string): void;
  stop(): void;
} {
  let id: string | undefined;
  let settled = false;
  let finish: (path: string) => void = () => {};
  let fail: (error: Error) => void = () => {};
  const queued: Array<{ id?: string; ok: boolean; path?: string; message?: string }> = [];
  const done = new Promise<{ path: string }>((resolve, reject) => {
    finish = (path) => {
      if (!settled) {
        settled = true;
        resolve({ path });
      }
    };
    fail = (error) => {
      if (!settled) {
        settled = true;
        reject(error);
      }
    };
  });
  const stopDone = host.on("download.done", (data) => {
    const payload = data as { id?: string; path?: string };
    take(payload.id, true, payload.path);
  });
  const stopError = host.on("download.error", (data) => {
    const payload = data as { id?: string; message?: string };
    take(payload.id, false, undefined, payload.message);
  });
  function take(eventId: string | undefined, ok: boolean, path?: string, message?: string) {
    if (id === undefined) {
      queued.push({ id: eventId, ok, path, message });
      return;
    }
    if (eventId !== id) return;
    stop();
    if (ok && path) finish(path);
    else fail(new Error(message || "下载失败。"));
  }
  function stop() {
    stopDone();
    stopError();
  }
  return {
    done,
    arm(next) {
      id = next;
      const match = queued.find((event) => event.id === next);
      if (!match) return;
      stop();
      if (match.ok && match.path) finish(match.path);
      else fail(new Error(match.message || "下载失败。"));
    },
    stop,
  };
}

export async function downloadWithFallback(
  target: DownloadTarget,
  onStart?: (id: string) => void,
): Promise<{ id: string; path: string }> {
  if (!host.available()) throw new Error("当前环境没有手机宿主，不能写缓存文件。");
  const referers = target.platform === "x" ? X_DOWNLOAD_REFERERS : [DOUYIN_REFERER];
  const userAgent = target.platform === "x" ? X_USER_AGENT : DOUYIN_USER_AGENT;
  let last = "下载失败。";
  for (const url of target.urls) {
    for (const referer of referers) {
      const headers: Record<string, string> = { "User-Agent": userAgent };
      if (referer) headers.Referer = referer;
      const watch = watchDownload();
      try {
        const started = (await host.call("download.start", {
          url,
          headers,
          fileName: target.fileName,
          kind: galleryKind(target),
        })) as { id?: string };
        if (!started.id) throw new Error("宿主没有返回下载编号。");
        onStart?.(started.id);
        watch.arm(started.id);
        const done = await watch.done;
        return { id: started.id, path: done.path };
      } catch (error) {
        watch.stop();
        last = error instanceof Error ? error.message : String(error);
        if (last.includes("已取消")) throw new Error(last);
      }
    }
  }
  throw new Error(last);
}
