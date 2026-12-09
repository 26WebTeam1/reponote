import test from "node:test";
import assert from "node:assert/strict";
import { interviewQuestions } from "./interviewQuestions.js";
test("existing stored concept questions work without a new analysis field", () => {
  const result=interviewQuestions({payload:{concepts:[{name:"트랜잭션",question:"왜 트랜잭션을 사용하나요?",answer:"함께 반영합니다.",application:"이미지 교체"}]},
    files:[{id:"f",path:"ImageService.java",ranges:[{concept:"다른 개념"},{concept:"트랜잭션"}]}]});
  assert.equal(result[0].answer,"함께 반영합니다.");
  assert.deepEqual(result[0].codeLinks,[{fileId:"f",path:"ImageService.java",rangeIndex:1}]);
});
test("blank and duplicate questions are skipped and missing evidence is not invented", () => {
  assert.deepEqual(interviewQuestions(),[]);
  const result=interviewQuestions({payload:{concepts:[{name:"A",question:" "},{name:"B",question:" 질문? "},{name:"C",question:"질문?"}]},
    files:[{id:"f",path:"A.java",ranges:[{concept:"A"}]}]});
  assert.equal(result.length,1);assert.equal(result[0].answer,"");assert.deepEqual(result[0].codeLinks,[]);
});
