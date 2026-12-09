import test from "node:test";
import assert from "node:assert/strict";
import { commitUrl, reviewItems } from "./analysisReview.js";
const sha = "a".repeat(40);
test("commit links use only the repository and a full SHA", () => {
  assert.equal(commitUrl("https://github.com/team/repo.git", sha), `https://github.com/team/repo/commit/${sha}`);
  for (const url of ["javascript:alert(1)", "https://github.com.evil.test/team/repo", "https://user@github.com/team/repo", "https://github.com/team/repo/tree/main"])
    assert.equal(commitUrl(url, sha), null);
  assert.equal(commitUrl("https://github.com/team/repo", "unknown"), null);
});
test("legacy notices remain visible without guessed commits", () => {
  const items = reviewItems({limitations:["설명 제외: 기여 항목", "설명 제외: 기여 항목", "일반적인 분석 범위"]});
  assert.equal(items.length, 1);
  assert.deepEqual(items[0].commitShas, []);
  assert.equal(items[0].action, "legacy");
});
test("structured entries retain their metadata and deduplicate", () => {
  const item={title:"사진 삭제",reason:"프론트 근거 없음",action:"reduced",commitShas:[sha],evidenceIds:[]};
  assert.deepEqual(reviewItems({reviewItems:[item,item],limitations:["설명 제외: 옛 문장"]}),[item]);
  assert.deepEqual(reviewItems(), []);
});
test("legacy excluded title is retained without extracting a guessed SHA", () => {
  const [item]=reviewItems({limitations:["설명 제외: contributions / 로그인 초기값 항목은 저장값과 맞지 않습니다."]});
  assert.equal(item.title,"로그인 초기값");
  assert.equal(item.reason,"저장값과 맞지 않습니다.");
  assert.deepEqual(item.commitShas,[]);
});
