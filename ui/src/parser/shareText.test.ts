import { expect, test } from "nsh/test";
import { xStatusId, xSyndicationUrl } from "./xLinks";
import { extractShareLink } from "./shareText";

test("extracts a douyin share url and a bare short link", () => {
  const text =
    "7.92 :9pm TLJ:/ u@F.Hi 04/03 爱情公寓｜第三季｜第257集  https://v.douyin.com/J4IQiholWbo/ 复制此链接，打开Dou音搜索，直接观看视频！";
  expect(extractShareLink(text).url).toBe("https://v.douyin.com/J4IQiholWbo/");
  expect(extractShareLink("6.97 不上班  https://v.douyin.com/PkQJMi_Sb00/ 复制此链接").url).toBe(
    "https://v.douyin.com/PkQJMi_Sb00/",
  );
  expect(extractShareLink("复制打开抖音 v.douyin.com/PkQJMi_Sb00/ 看看").url).toBe("https://v.douyin.com/PkQJMi_Sb00/");
  expect(extractShareLink("看看 https://www.douyin.com/video/7445285776618482979").url).toBe(
    "https://www.douyin.com/video/7445285776618482979",
  );
});

test("prefers a supported link and strips trailing punctuation", () => {
  expect(
    extractShareLink("来源 https://example.com/a 作品 https://www.iesdouyin.com/share/video/7624728488368732900/").url,
  ).toBe("https://www.iesdouyin.com/share/video/7624728488368732900/");
  expect(extractShareLink("https://v.douyin.com/J4IQiholWbo/复制此链接").url).toBe("https://v.douyin.com/J4IQiholWbo/");
  expect(extractShareLink("（https://v.douyin.com/J4IQiholWbo/）").url).toBe("https://v.douyin.com/J4IQiholWbo/");
  expect(() => extractShareLink("   ")).toThrow("没有内容");
  expect(() => extractShareLink("复制打开抖音，但是没有地址")).toThrow("没有找到链接");
  expect(() => extractShareLink("看这个 https://example.com/video")).toThrow("不是抖音");
});

test("keeps an X share link and drops its tracking query from the id", () => {
  const url = "https://x.com/animel7316/status/2125245578590531786?a=1pY7pvdvyCZcA3wT3hc&s=20";
  const link = extractShareLink(`看看 ${url}`);
  expect(link.platform).toBe("x");
  expect(link.url).toBe(url);
  expect(xStatusId(link.url)).toBe("2125245578590531786");
  const syndication = xSyndicationUrl(xStatusId(link.url)!);
  expect(syndication).toContain("id=2125245578590531786");
  expect(syndication).not.toContain("a=");
  expect(extractShareLink("https://x.com/a/status/20 以及 https://v.douyin.com/J4IQiholWbo/").platform).toBe("x");
  expect(extractShareLink("转发 https://t.co/YJzmGUZb2B").platform).toBe("x");
});
