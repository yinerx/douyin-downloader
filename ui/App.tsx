import { Input } from "nsh/base";
import { Clipboard, host, mount, Scroll, signal, Text, View, WebView, type WebViewRef } from "nsh";
import {
  awemeIdFromUrl,
  DOUYIN_REFERER,
  DOUYIN_USER_AGENT,
  douyinProbeScript,
  douyinWebUrl,
  parseDouyinRouter,
  type DouyinMedia,
} from "./src/parser/douyin";
import { downloadWithFallback, galleryKind, targetFromDouyin, targetFromX, type DownloadTarget } from "./src/download";
import { fetchXPost, liveGet } from "./src/parser/xClient";
import type { XPost } from "./src/parser/xPost";
import { extractShareLink } from "./src/parser/shareText";

const input = signal("");
const status = signal("粘贴抖音或 X 的分享链接。");
const progress = signal(0);
const busy = signal(false);
const resultTitle = signal("");
const resultMeta = signal("");
const douyinPage = signal("");
const downloadId = signal("");

let target: DownloadTarget | undefined;
let web!: WebViewRef;
let probedId = "";

if (host.available()) {
  const shared = host.params.sharedText;
  if (typeof shared === "string" && shared !== "") input.set(shared);
  host.on("download.progress", (data) => {
    const payload = data as { received?: number; total?: number };
    const received = Number(payload?.received ?? 0);
    const total = Number(payload?.total ?? 0);
    progress.set(total > 0 ? Math.min(1, received / total) : 0);
    status.set(total > 0 ? `正在下载 ${Math.round((received / total) * 100)}%` : `正在下载 ${received} 字节`);
  });
}

function resetResult() {
  target = undefined;
  resultTitle.set("");
  resultMeta.set("");
  progress.set(0);
  downloadId.set("");
  douyinPage.set("");
  probedId = "";
}

async function pasteClipboard() {
  const text = await Clipboard.readText();
  input.set(text);
  status.set(text.trim() === "" ? "剪贴板是空的。" : "已粘贴剪贴板。");
}

async function parseInput() {
  resetResult();
  busy.set(true);
  status.set("正在解析…");
  try {
    const link = extractShareLink(input());
    if (link.platform === "x") {
      const post = await fetchXPost(link.url, liveGet);
      showX(post);
    } else {
      const page = douyinWebUrl(link.url);
      status.set("正在用页面读取抖音作品…");
      douyinPage.set(page);
      web.load({
        src: page,
        headers: { "User-Agent": DOUYIN_USER_AGENT, Referer: DOUYIN_REFERER },
      });
    }
  } catch (error) {
    status.set(error instanceof Error ? error.message : "解析失败。");
  } finally {
    busy.set(false);
  }
}

function showX(post: XPost) {
  const video = post.videos[0];
  if (!video) {
    status.set("这条帖子没有视频。");
    return;
  }
  target = targetFromX(video, post.author, post.text);
  resultTitle.set(post.text || "X 视频");
  resultMeta.set(`${post.author || "X"} · ${video.urls.length} 个清晰度 · 选用最高码率`);
  status.set("解析完成，可以下载。");
}

function armDouyinProbe(awemeId: string) {
  if (probedId === awemeId) return;
  probedId = awemeId;
  web?.injectJavaScript(douyinProbeScript(awemeId));
}

function onDouyinMessage(data: string) {
  const id = awemeIdFromUrl(douyinPage()) ?? probedId;
  if (!id) return;
  try {
    const media: DouyinMedia = parseDouyinRouter(data, id);
    target = targetFromDouyin(media);
    resultTitle.set(media.title);
    resultMeta.set(`${media.author || "抖音"} · ${media.kind === "image" ? "图文" : "无水印视频"}`);
    status.set("解析完成，可以下载。");
    douyinPage.set("");
  } catch (error) {
    status.set(error instanceof Error ? error.message : "抖音页面没有返回作品。");
  }
}

async function save() {
  if (!target) {
    status.set("还没有解析结果。");
    return;
  }
  if (!host.available()) {
    status.set("当前环境没有手机宿主。下载、相册和分享只在安装后的 App 里可用。");
    return;
  }
  busy.set(true);
  progress.set(0);
  try {
    const saved = await downloadWithFallback(target, (id) => downloadId.set(id));
    downloadId.set(saved.id);
    const uri = (await host.call("gallery.save", { path: saved.path, kind: galleryKind(target) })) as {
      uri?: string;
    };
    status.set(uri.uri ? "已保存到相册。" : "已保存。");
    progress.set(1);
  } catch (error) {
    status.set(error instanceof Error ? error.message : "下载失败。");
  } finally {
    busy.set(false);
  }
}

async function shareResult() {
  if (!host.available()) {
    status.set("当前环境没有手机宿主，不能分享。");
    return;
  }
  const page = input().trim();
  await host.call("share", { url: page, mime: "text/plain" });
}

async function cancelDownload() {
  const id = downloadId();
  if (!id || !host.available()) return;
  await host.call("download.cancel", { id });
  status.set("已取消下载。");
  busy.set(false);
}

function App() {
  const page = douyinPage();
  const fraction = progress();
  return (
    <View style={{ flex: 1, backgroundColor: "#0f0f15" }}>
      <Scroll style={{ flex: 1 }} contentStyle={{ paddingTop: 52, paddingHorizontal: 20, paddingBottom: 32, gap: 16 }}>
        <Text style={{ color: "#f4f1ff", fontSize: 22 }}>视频下载</Text>
        <Text style={{ color: "#b7b3c9", fontSize: 14 }}>抖音和 X · NSH 试验</Text>
        <View style={{ position: "relative", height: 132, borderRadius: 28, overflow: "hidden", backgroundColor: "#2a1468" }}>
          <View style={{ position: "absolute", top: -20, left: -10, width: 140, height: 140, borderRadius: 70, backgroundColor: "#ff7ad9" }} />
          <View style={{ position: "absolute", right: -20, bottom: -30, width: 160, height: 160, borderRadius: 80, backgroundColor: "#7aa2ff" }} />
          <View
            style={{
              position: "absolute",
              left: 16,
              right: 16,
              top: 36,
              padding: 16,
              borderRadius: 22,
              backgroundColor: "rgba(255,255,255,0.18)",
              backdropFilter: "blur(24px)",
            }}
          >
            <Text style={{ color: "#ffffff", fontSize: 16 }}>液态玻璃</Text>
            <Text style={{ color: "rgba(255,255,255,0.86)", fontSize: 13 }}>backdropFilter · Android 12 及以上</Text>
          </View>
        </View>
        <Input
          value={input()}
          placeholder="粘贴分享链接"
          onChange={(event) => input.set(event.value)}
          style={{ color: "#f4f1ff", backgroundColor: "#1b1b24", borderRadius: 16, paddingHorizontal: 14, paddingVertical: 12 }}
        />
          <View style={{ display: "flex", flexDirection: "row", gap: 10 }}>
          <Text onPress={() => void pasteClipboard()} style={pill}>粘贴</Text>
          <Text onPress={() => void parseInput()} style={pill}>解析</Text>
          <Text onPress={() => void save()} style={pill}>下载</Text>
        </View>
        <View style={{ height: 8, borderRadius: 4, backgroundColor: "#2a2a33", overflow: "hidden" }}>
          <View style={{ height: 8, width: `${Math.round(fraction * 100)}%`, backgroundColor: "#A9A4FF" }} />
        </View>
        <View style={{ backgroundColor: "#17171f", borderRadius: 20, padding: 16, gap: 6 }}>
          <Text style={{ color: "#f4f1ff", fontSize: 16 }}>{resultTitle() || "解析结果"}</Text>
          <Text style={{ color: "#b7b3c9", fontSize: 13 }}>{resultMeta() || status()}</Text>
          <Text style={{ color: "#d7d3ea", fontSize: 13 }}>{status()}</Text>
        </View>
          <View style={{ display: "flex", flexDirection: "row", gap: 10 }}>
          <Text onPress={() => void shareResult()} style={quiet}>分享链接</Text>
          <Text onPress={() => void cancelDownload()} style={quiet}>取消</Text>
        </View>
        <WebView
          ref={web}
          style={{ height: page === "" ? 0 : 180, borderRadius: 16 }}
          userAgent={DOUYIN_USER_AGENT}
          onLoad={(event) => {
            const id = awemeIdFromUrl(event.url);
            if (id) armDouyinProbe(id);
          }}
          onNavigationStateChange={(event) => {
            const id = awemeIdFromUrl(event.url);
            if (id) armDouyinProbe(id);
          }}
          onMessage={(event) => onDouyinMessage(event.data)}
        />
      </Scroll>
    </View>
  );
}

const pill = {
  color: "#1b1233",
  backgroundColor: "#A9A4FF",
  borderRadius: 999,
  paddingHorizontal: 16,
  paddingVertical: 10,
  overflow: "hidden" as const,
};

const quiet = {
  color: "#d7d3ea",
  backgroundColor: "#24242e",
  borderRadius: 999,
  paddingHorizontal: 16,
  paddingVertical: 10,
  overflow: "hidden" as const,
};

mount(App);
