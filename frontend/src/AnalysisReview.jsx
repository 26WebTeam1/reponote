import React from "react";
import { commitUrl, reviewItems } from "./analysisReview.js";

export function AnalysisReview({ payload, repositoryUrl }) {
  const items = reviewItems(payload);
  if (!items.length) return null;
  return <section className="analysis-review" aria-labelledby="analysis-review-title">
    <div className="review-heading"><h2 id="analysis-review-title">확인이 필요한 분석</h2><span>{items.length}개</span></div>
    <p>설명에서 제외하거나 범위를 줄인 항목입니다. 기능이 구현되지 않았다는 뜻은 아니에요.</p>
    <div className="review-cards">{items.map((item, i) => <article className="review-card" key={i}>
      <span className="review-badge">{item.action === "excluded" ? "항목 제외" : item.action === "reduced" ? "설명 범위 축소" : "이전 기록"}</span>
      <h3>{item.title}</h3>
      <dl><dt>이유</dt><dd>{item.reason.replace(/technical:/g, "상세 설명:").replace(/summary:/g, "요약:").replace(/title:/g, "제목:")}</dd>
        <dt>확인할 커밋</dt><dd className="review-commits">{item.commitShas?.length ? item.commitShas.map(sha => {
          const href = commitUrl(repositoryUrl, sha);
          return href ? <a href={href} key={sha} target="_blank" rel="noopener noreferrer" aria-label={`커밋 ${sha.slice(0, 7)} 확인 (새 탭)`}>{sha.slice(0, 7)} ↗</a>
            : <code key={sha}>{sha}</code>;
        }) : <span>커밋 정보 없음 · 이 기록만으로 연결할 커밋을 확인할 수 없어요.</span>}</dd>
      </dl>
      {item.detail && <details className="review-original"><summary>이전 기록 원문</summary><p>{item.detail}</p></details>}
    </article>)}</div>
  </section>;
}
