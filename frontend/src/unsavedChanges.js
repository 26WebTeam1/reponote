const editors = new Set();

export function registerEditor(readState) {
  editors.add(readState);
  return () => editors.delete(readState);
}

export function hasUnsavedChanges() {
  return [...editors].some((read) => {
    const state = read();
    return state.dirty || state.saving;
  });
}

export function confirmLeave() {
  const states = [...editors].map((read) => read());
  if (states.some((state) => state.saving)) {
    window.alert("저장 중이에요. 저장이 끝난 뒤 이동해주세요.");
    return false;
  }
  return !states.some((state) => state.dirty) || window.confirm(
    "저장하지 않은 내용이 있어요. 저장하지 않고 이동할까요?",
  );
}
