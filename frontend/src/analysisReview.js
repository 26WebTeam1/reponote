export function commitUrl(repositoryUrl, sha) {
  if (!/^[a-f0-9]{40}$/i.test(sha || "")) return null;
  try {
    const url = new URL(repositoryUrl);
    const path = url.pathname.replace(/\/+$/, "").replace(/\.git$/, "");
    if (url.protocol !== "https:" || url.hostname !== "github.com" || url.port || url.username || url.password
      || !/^\/[\w.-]+\/[\w.-]+$/.test(path)) return null;
    return `https://github.com${path}/commit/${sha}`;
  } catch { return null; }
}

export function reviewItems(payload = {}) {
  const structured = Array.isArray(payload.reviewItems) ? payload.reviewItems : [];
  if (structured.length) return [...new Map(structured.map(item => [JSON.stringify(item), item])).values()];
  return [...new Set(payload.limitations || [])]
    .filter(text => /^(설명 제외:|설명 검토:|기여 범위 확인:|자동 코드 검사에서)/.test(text))
    .map(text => {
      const excluded = text.match(/^설명 제외: [^/]+ \/ (.*?) 항목은 (.*)$/);
      const scope = text.match(/^기여 범위 확인: (.*?)의 인용/);
      const title = excluded?.[1] || (scope ? payload.contributions?.find(c => c.id === scope[1])?.title || scope[1]
        : text.startsWith("자동 코드 검사에서") ? "아키텍처 연결 검토" : "이전 분석의 확인 필요 항목");
      const reason = excluded?.[2] || (scope ? "인용한 커밋·파일의 변경 근거를 확인하지 못해 설명을 제외한 기록입니다."
        : text.startsWith("자동 코드 검사에서") ? "코드에서 근거를 확인하지 못한 연결을 제외한 기록입니다." : text);
      return { title, reason, detail: text, action: "legacy", commitShas: [], evidenceIds: [] };
    });
}
