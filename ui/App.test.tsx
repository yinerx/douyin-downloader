import { expect, open, test } from "nsh/test";

test("shows the glass card and the parse actions", async () => {
  const app = await open("./App.tsx");
  expect(app.texts()).toContain("视频下载");
  expect(app.texts()).toContain("液态玻璃");
  expect(app.texts()).toContain("解析");
  expect(app.texts().join("\n")).toContain("backdropFilter");
});
