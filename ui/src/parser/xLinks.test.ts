import { expect, test } from "nsh/test";
import { isXHost, isXShortLink, xEndpoints, xStatusId, xSyndicationUrl, xToken } from "./xLinks";

test("reads the status id and ignores the tracking query", () => {
  expect(xStatusId("https://x.com/SpaceX/status/2121715216597827756?s=20&t=abc")).toBe("2121715216597827756");
  expect(xStatusId("https://twitter.com/UltimaShadowX/status/1577719286659006464")).toBe("1577719286659006464");
  expect(xStatusId("https://mobile.twitter.com/user/status/1600649710662213632/video/2")).toBe("1600649710662213632");
  expect(xStatusId("https://x.com/i/web/status/2100630863679529243")).toBe("2100630863679529243");
  expect(xStatusId("https://twitter.com/jack/statuses/20")).toBe("20");
  expect(xStatusId("https://x.com/animel7316/status/2125245578590531786?a=1pY7pvdvyCZcA3wT3hc&s=20")).toBe(
    "2125245578590531786",
  );
  expect(xStatusId("https://t.co/YJzmGUZb2B")).toBeUndefined();
  expect(isXShortLink("https://t.co/YJzmGUZb2B")).toBe(true);
  expect(isXHost("https://fxtwitter.com/SpaceX/status/1")).toBe(true);
});

test("token matches the embed script", () => {
  expect(xToken("20")).toBe("6dq1a2xwd93");
  expect(xToken("1")).toBe("bhi2ay3f28n");
  expect(xToken("2121715216597827756")).toBe("555kc5qp2g");
  expect(xToken("1577719286659006464")).toBe("3tojuiek1l");
  expect(xToken("2100630863679529243")).toBe("53bbr4ojtmw");
  expect(xToken("2125245578590531786")).toBe("55gnm1ipsbr");
  expect(xSyndicationUrl("2121715216597827756")).toContain("token=555kc5qp2g");
  const syndication = xSyndicationUrl("2125245578590531786");
  expect(syndication).toContain("id=2125245578590531786");
  expect(syndication).not.toContain("a=");
  expect(syndication).not.toContain("s=20");
  expect(xEndpoints("20")).toHaveLength(3);
});
