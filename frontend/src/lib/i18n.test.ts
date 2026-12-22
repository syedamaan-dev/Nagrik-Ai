import { describe, expect, it } from "vitest";
import { SUPPORTED_LANGUAGES, translateLabel } from "./i18n";

describe("shared locale selection", () => {
  it("offers English, Hindi, and Telugu", () => {
    expect(SUPPORTED_LANGUAGES.map((item) => item.code)).toEqual([
      "en-IN",
      "hi-IN",
      "te-IN",
    ]);
  });

  it("localizes fixed journey labels and preserves canonical values", () => {
    expect(translateLabel("New Session", "hi-IN")).toBe("नया सत्र");
    expect(translateLabel("New Session", "te-IN")).toBe("కొత్త సెషన్");
    expect(translateLabel("APPLICANT_CATEGORY", "hi-IN")).toBe(
      "APPLICANT_CATEGORY"
    );
    expect(translateLabel("not in the dictionary", "te-IN")).toBe(
      "not in the dictionary"
    );
  });
});
