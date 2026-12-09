export function interviewQuestions(analysis = {}) {
  const questions = new Map();
  for (const concept of analysis.payload?.concepts || []) {
    const question = concept.question?.trim();
    if (!question) continue;
    const key = question.replace(/\s+/g, " ");
    if (questions.has(key)) continue;
    const codeLinks = (analysis.files || []).flatMap(file => {
      const index = (file.ranges || []).findIndex(range => range.concept === concept.name);
      return index < 0 ? [] : [{ fileId: file.id, path: file.path || file.name, rangeIndex: index }];
    });
    questions.set(key, { question, concept: concept.name, answer: concept.answer?.trim() || "",
      application: concept.application?.trim() || "", codeLinks });
  }
  return [...questions.values()];
}
