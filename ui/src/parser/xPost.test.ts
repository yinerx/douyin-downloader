import { expect, test } from "nsh/test";
import { ParseError } from "./parseError";
import { fetchXPost } from "./xClient";
import { parseXPost, xMediaError, XVariants, type XVariant } from "./xPost";

test("picks the highest bitrate mp4 and skips the playlist", () => {
  const variants: XVariant[] = [
    { url: "https://video.twimg.com/a/pl/video.m3u8?tag=12", contentType: "application/x-mpegURL" },
    { url: "https://video.twimg.com/a/vid/480x270/low.mp4?tag=12", contentType: "video/mp4", bitrate: 256000 },
    { url: "https://video.twimg.com/a/vid/640x360/mid.mp4?tag=12", contentType: "video/mp4", bitrate: 832000 },
    { url: "https://video.twimg.com/a/vid/1280x720/high.mp4?tag=12", contentType: "video/mp4", bitrate: 2176000 },
  ];
  expect(XVariants.best(variants)?.url).toBe("https://video.twimg.com/a/vid/1280x720/high.mp4?tag=12");
  expect(XVariants.best(variants)?.bitrate).toBe(2176000);
  expect(XVariants.ranked(variants)).toHaveLength(3);
});

test("keeps a gif mp4 when its bitrate is zero", () => {
  const best = XVariants.best([
    { url: "https://video.twimg.com/tweet_video/HSbkx59W0AENuVq.mp4", contentType: "video/mp4", bitrate: 0 },
  ]);
  expect(best?.url).toBe("https://video.twimg.com/tweet_video/HSbkx59W0AENuVq.mp4");
});

test("parses a syndication video ladder", () => {
  const post = parseXPost(REAL_VIDEO);
  expect(post.id).toBe("1577719286659006464");
  expect(post.author).toBe("Ultima");
  expect(post.videos).toHaveLength(1);
  const video = post.videos[0]!;
  expect(video.index).toBe(1);
  expect(video.kind).toBe("video");
  expect(video.durationMs).toBe(4266);
  expect(video.thumbnailUrl).toBe(
    "https://pbs.twimg.com/ext_tw_video_thumb/1577719236209922048/pu/img/_3it9Ld7aLBKLEOF.jpg",
  );
  expect(video.urls[0]).toBe(
    "https://video.twimg.com/ext_tw_video/1577719236209922048/pu/vid/1280x720/-vn5a15qiFtZbg9q.mp4?tag=12",
  );
  expect(video.bitrate).toBe(2176000);
  expect(video.urls.some((url) => url.includes(".m3u8"))).toBe(false);
});

test("parses every video and skips photos", () => {
  const post = parseXPost(MULTI_AND_PHOTO);
  expect(post.videos.map((video) => video.index)).toEqual([1, 2]);
  expect(post.videos.map((video) => video.kind)).toEqual(["video", "gif"]);
  expect(post.videos[0]?.durationMs).toBe(2100);
  expect(post.videos[1]?.durationMs).toBeUndefined();
  expect(post.videos[1]?.urls).toEqual(["https://video.twimg.com/tweet_video/gif.mp4"]);
});

test("parses an animated gif and a mirror duration in seconds", () => {
  const gif = parseXPost(GIF);
  expect(gif.videos[0]?.kind).toBe("gif");
  expect(gif.author).toBe("Chrome for Developers");
  expect(gif.videos[0]?.urls).toEqual(["https://video.twimg.com/tweet_video/HSbkx59W0AENuVq.mp4"]);
  const mirror = parseXPost(MIRROR);
  expect(mirror.id).toBe("2121715216597827756");
  expect(mirror.author).toBe("SpaceX");
  expect(mirror.videos[0]?.durationMs).toBe(92720);
  expect(mirror.videos[0]?.urls[0]).toBe("https://video.twimg.com/amplify_video/high.mp4");
});

test("reports posts without video, deleted posts, and rejected apis", () => {
  expect(() =>
    parseXPost(`{"__typename":"Tweet","id_str":"20","text":"just setting up my twttr","user":{"name":"jack"}}`),
  ).toThrow("没有视频");
  expect(() =>
    parseXPost(
      `{"__typename":"TweetTombstone","tombstone":{"text":{"text":"This Post was deleted by the Post author. Learn more"}}}`,
    ),
  ).toThrow("已删除");
  expect(() => parseXPost(`{"code":401,"message":"PRIVATE_TWEET","tweet":null}`)).toThrow("受保护");
  expect(() => parseXPost(`{"code":404,"message":"NOT_FOUND","tweet":null}`)).toThrow("已删除");
  expect(() =>
    parseXPost(
      `{"__typename":"TweetTombstone","tombstone":{"text":{"text":"Age-restricted adult content. Log in to X to view this content."}}}`,
    ),
  ).toThrow("登录");
  expect(() => parseXPost("<html>Just a moment</html>", 403)).toThrow("接口");
  try {
    parseXPost("<html>Just a moment</html>", 403);
  } catch (error) {
    expect(error instanceof ParseError).toBe(true);
    expect((error as ParseError).definitive).toBe(false);
  }
  expect(() => parseXPost(`{"code":403,"message":"AGE_RESTRICTED","tweet":null}`)).toThrow("登录");
  expect(() => parseXPost("{}", 429)).toThrow("太频繁");
  expect(() => parseXPost(`{"code":429,"message":"RATE_LIMIT","tweet":null}`)).toThrow("太频繁");
});

test("describes a video server rejection", () => {
  expect(xMediaError([403, 403], false, false)).toContain("拒绝了下载");
  expect(xMediaError([404], false, false)).toContain("不存在");
  expect(xMediaError([401], false, false)).toContain("登录");
  expect(xMediaError([], true, false)).toContain("网络");
});

test("falls through api, fxtwitter, then vxtwitter", async () => {
  const calls: string[] = [];
  const post = await fetchXPost("https://x.com/SpaceX/status/20?s=20", async (url) => {
    calls.push(url);
    if (url.includes("syndication")) return { status: 200, body: "{}", finalUrl: url };
    if (url.includes("fxtwitter")) return { status: 500, body: "", finalUrl: url };
    return { status: 200, body: MIRROR.replace("2121715216597827756", "20"), finalUrl: url };
  });
  expect(calls).toHaveLength(3);
  expect(post.id).toBe("20");
  expect(post.videos[0]?.urls[0]).toContain("high.mp4");
});

test("stops when the first api says the post is gone", async () => {
  let calls = 0;
  await expect(
    fetchXPost("https://x.com/a/status/20", async (url) => {
      calls += 1;
      return { status: 200, body: `{"code":404,"message":"NOT_FOUND","tweet":null}`, finalUrl: url };
    }),
  ).rejects.toThrow("已删除");
  expect(calls).toBe(1);
});

const REAL_VIDEO = `{
  "__typename": "Tweet",
  "id_str": "1577719286659006464",
  "text": "Test https://t.co/Y3KEZD7Dad",
  "user": {"name": "Ultima", "screen_name": "UltimaShadowX"},
  "mediaDetails": [{
    "type": "video",
    "media_url_https": "https://pbs.twimg.com/ext_tw_video_thumb/1577719236209922048/pu/img/_3it9Ld7aLBKLEOF.jpg",
    "video_info": {
      "duration_millis": 4266,
      "variants": [
        {"content_type": "application/x-mpegURL", "url": "https://video.twimg.com/ext_tw_video/1577719236209922048/pu/pl/pdjnI7aX8FPr2U7I.m3u8?tag=12"},
        {"bitrate": 256000, "content_type": "video/mp4", "url": "https://video.twimg.com/ext_tw_video/1577719236209922048/pu/vid/480x270/yfq7UU_fWpZREmGM.mp4?tag=12"},
        {"bitrate": 832000, "content_type": "video/mp4", "url": "https://video.twimg.com/ext_tw_video/1577719236209922048/pu/vid/640x360/QWIQHVYmWE767xhu.mp4?tag=12"},
        {"bitrate": 2176000, "content_type": "video/mp4", "url": "https://video.twimg.com/ext_tw_video/1577719236209922048/pu/vid/1280x720/-vn5a15qiFtZbg9q.mp4?tag=12"}
      ]
    }
  }]
}`;

const MULTI_AND_PHOTO = `{
  "__typename": "Tweet",
  "id_str": "100",
  "text": "photo and clips",
  "user": {"name": "甲"},
  "mediaDetails": [
    {"type": "photo", "media_url_https": "https://pbs.twimg.com/media/photo.jpg"},
    {"type": "video", "media_url_https": "https://pbs.twimg.com/ext_tw_video_thumb/second.jpg", "video_info": {"duration_millis": 2100, "variants": [
      {"bitrate": 832000, "content_type": "video/mp4", "url": "https://video.twimg.com/ext_tw_video/low.mp4"},
      {"bitrate": 2176000, "content_type": "video/mp4", "url": "https://video.twimg.com/ext_tw_video/high.mp4"}
    ]}},
    {"type": "animated_gif", "media_url_https": "https://pbs.twimg.com/tweet_video_thumb/gif.jpg", "video_info": {"variants": [
      {"bitrate": 0, "content_type": "video/mp4", "url": "https://video.twimg.com/tweet_video/gif.mp4"}
    ]}}
  ]
}`;

const GIF = `{
  "__typename": "Tweet",
  "id_str": "2100630863679529243",
  "text": "Modern Web Guidance",
  "user": {"name": "Chrome for Developers", "screen_name": "ChromiumDev"},
  "mediaDetails": [{
    "type": "animated_gif",
    "media_url_https": "https://pbs.twimg.com/tweet_video_thumb/HSbkx59W0AENuVq.jpg",
    "video_info": {"variants": [
      {"bitrate": 0, "content_type": "video/mp4", "url": "https://video.twimg.com/tweet_video/HSbkx59W0AENuVq.mp4"}
    ]}
  }]
}`;

const MIRROR = `{
  "code": 200,
  "message": "OK",
  "tweet": {
    "id": "2121715216597827756",
    "text": "Mechazilla catches Starship!",
    "author": {"name": "SpaceX", "screen_name": "SpaceX"},
    "media": {"videos": [{
      "type": "video",
      "url": "https://video.twimg.com/amplify_video/high.mp4?tag=29",
      "thumbnail_url": "https://pbs.twimg.com/amplify_video_thumb/poster.jpg",
      "duration": 92.72,
      "variants": [
        {"url": "https://video.twimg.com/amplify_video/video.m3u8", "bitrate": 0, "content_type": "application/x-mpegURL"},
        {"url": "https://video.twimg.com/amplify_video/low.mp4", "bitrate": 256000, "content_type": "video/mp4"},
        {"url": "https://video.twimg.com/amplify_video/high.mp4", "bitrate": 25128000, "content_type": "video/mp4"}
      ]
    }]}
  }
}`;
