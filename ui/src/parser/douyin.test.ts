import { expect, test } from "nsh/test";
import {
  awemeIdFromUrl,
  douyinProbeScript,
  douyinWebUrl,
  noWatermarkUrls,
  parseDouyinRouter,
  routerJsonFromHtml,
} from "./douyin";

const URI = "v0d00fg10000d787jq7og65p3g4j12r0";

test("builds play urls and drops the watermark endpoint", () => {
  const watermarked = `https://aweme.snssdk.com/aweme/v1/playwm/?line=0&logo_name=aweme_diversion_search&ratio=720p&video_id=${URI}`;
  const urls = noWatermarkUrls(URI, watermarked);
  expect(urls.some((url) => url.includes("playwm"))).toBe(false);
  expect(urls[0]).toBe(`https://aweme.snssdk.com/aweme/v1/play/?video_id=${URI}&ratio=1080p&line=0`);
  expect(urls.some((url) => url.includes("ratio=720p") && url.includes("/aweme/v1/play/"))).toBe(true);
  expect(urls.some((url) => url.includes("watermark=0"))).toBe(true);
  expect(urls.some((url) => url.includes("logo_name=aweme_diversion_search"))).toBe(true);
  expect(() => noWatermarkUrls("https://evil.example/x")).toThrow("播放编号");
});

test("extracts router json and keeps braces inside strings", () => {
  const html = `<html><script>\nwindow._ROUTER_DATA = {"a":"{not}","b":1}</script></html>`;
  expect(routerJsonFromHtml(html)).toBe(`{"a":"{not}","b":1}`);
  expect(routerJsonFromHtml("<html>no data</html>")).toBeUndefined();
  expect(routerJsonFromHtml("window._ROUTER_DATA = not-json")).toBeUndefined();
});

test("probe script posts router data for one numeric aweme id", () => {
  const script = douyinProbeScript("7445285776618482979");
  expect(script).toContain("window.nsh.postMessage");
  expect(script).toContain("window._ROUTER_DATA");
  expect(script).toContain("7445285776618482979");
  expect(script).toContain("play_addr");
  expect(() => douyinProbeScript("abc")).toThrow("aweme id");
  expect(douyinWebUrl("https://www.douyin.com/video/7445285776618482979")).toBe(
    "https://m.douyin.com/share/video/7445285776618482979/",
  );
  expect(awemeIdFromUrl("https://www.douyin.com/discover?modal_id=7445285776618482979")).toBe("7445285776618482979");
});

test("reads a video and an image post out of router data", () => {
  const video = parseDouyinRouter(
    JSON.stringify({
      loaderData: {
        video: {
          aweme_id: "7445285776618482979",
          desc: "一条视频",
          author: { nickname: "银耳" },
          video: {
            play_addr: {
              uri: URI,
              url_list: [`https://aweme.snssdk.com/aweme/v1/playwm/?video_id=${URI}&ratio=720p`],
            },
          },
        },
      },
    }),
    "7445285776618482979",
  );
  expect(video.kind).toBe("video");
  expect(video.author).toBe("银耳");
  expect(video.title).toBe("一条视频");
  expect(video.urls[0]).toContain("/aweme/v1/play/");
  expect(video.urls.some((url) => url.includes("playwm"))).toBe(false);

  const note = parseDouyinRouter(
    JSON.stringify({
      aweme_id: "7624728488368732900",
      desc: "图文",
      images: [{ url_list: ["http://p3.douyinpic.com/photo.jpeg"] }],
    }),
    "7624728488368732900",
  );
  expect(note.kind).toBe("image");
  expect(note.urls).toEqual(["https://p3.douyinpic.com/photo.jpeg"]);
});
