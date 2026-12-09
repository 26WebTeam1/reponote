import React from "react";
import { interviewQuestions } from "./interviewQuestions.js";

export function InterviewQuestions({ analysis, base, ready = true }) {
  const questions = interviewQuestions(analysis);
  return <section className="interview-questions" aria-labelledby="interview-questions-title">
    <div className="question-heading"><h2 id="interview-questions-title">면접 예상 질문</h2>
      {ready && questions.length > 0 && <span>{questions.length}개</span>}</div>
    {!ready ? <p>분석이 완료되면 프로젝트에서 사용한 개념을 바탕으로 예상 질문을 보여드려요.</p>
      : !questions.length ? <p>이 분석에는 저장된 예상 질문이 없어요. 새로 분석한 결과에 질문이 포함되면 여기에 표시됩니다.</p>
      : <><p>먼저 답변을 생각한 뒤 가이드를 펼쳐 보세요. 분석에 저장된 개념별 질문이며, 연결된 코드와 함께 확인할 수 있어요.</p>
      <div className="question-list">{questions.map((item, index) => <details className="question-card" key={item.question}>
        <summary><span className="question-number">Q{index + 1}</span><span className="question-text">{item.question}</span>
          <span className="question-toggle">답변 가이드</span></summary>
        <div className="question-answer">
          <span className="question-concept">{item.concept}</span>
          <h3>답변 준비 포인트</h3><p>{item.answer || "저장된 답변 가이드가 없어요. 관련 코드에서 실제 동작을 확인해 보세요."}</p>
          {item.application && <><h3>이 프로젝트에서의 적용</h3><p>{item.application}</p></>}
          {item.codeLinks.length > 0 ? <nav aria-label={`${item.question} 관련 코드`}>
            {item.codeLinks.map(link => <a key={link.fileId} href={`#/${base}/code/${encodeURIComponent(link.fileId)}/${link.rangeIndex}`}>{link.path} 코드 보기 →</a>)}
          </nav> : <p className="question-no-code">이 질문에 직접 연결된 코드 설명은 없어요.</p>}
        </div>
      </details>)}</div></>}
  </section>;
}
