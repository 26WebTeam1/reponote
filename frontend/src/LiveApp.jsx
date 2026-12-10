import { confirmLeave } from "./unsavedChanges";
import React, { useEffect, useState, useRef } from "react";
import {
  Github,
  Download,
  RefreshCw,
  Plus,
  LoaderCircle,
  Trash2,
} from "lucide-react";
import { Brand, Header } from "./Workspace";
import { Detail } from "./Analysis";
import { AnalysisProgress } from "./AnalysisProgress";
import { navigate, useRoute } from "./useWorkspace";
import { request, upload, adaptAnalysis, projectApi } from "./api";

function ErrorMessage({ error }) {
  return error ? (
    <p className="warning" role="alert">
      {error}
    </p>
  ) : null;
}
function Login() {
  const [health, setHealth] = useState(null);
  const [error, setError] = useState(
    location.hash.includes("error=")
      ? "GitHub 연결을 완료하지 못했어요. 다시 시도해주세요."
      : "",
  );
  useEffect(() => {
    request("/health")
      .then(setHealth)
      .catch((e) => setError(e.message));
  }, []);
  return (
    <main className="narrow">
      <div className="kicker">GITHUB CONNECT</div>
      <h1>내 프로젝트에서 시작하세요.</h1>
      <p>GitHub로 가입하고 직접 만든 코드를 다시 이해해 보세요.</p>
      <section className="panel form">
        <a className="btn primary" href="/oauth2/authorization/github">
          <Github size={18} />
          GitHub로 시작하기
        </a>
        {health && !health.githubConfigured && (
          <p>
            서버의 GitHub OAuth App과 토큰 암호화 키 설정이 필요해요. README의
            실행 설정을 확인하세요.
          </p>
        )}
        <ErrorMessage error={error} />
      </section>
    </main>
  );
}
function Profile({ profile, onDone, onRefresh, onLogout, loggingOut }) {
  const [name, setName] = useState(profile.name);
  const fileInput = useRef(null);
  const [file, setFile] = useState(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  return (
    <main className="narrow">
      <h1>프로필 확인</h1>
      <p>GitHub 계정 {profile.login}에 연결됐어요.</p>
      <form
        className="panel form"
        onSubmit={async (e) => {
          e.preventDefault();
          setBusy(true);
          setError("");
          try {
            if (file) await upload(file);
            await request("/me", {
              method: "PATCH",
              body: JSON.stringify({ name }),
            });
            await onDone();
          } catch (e) {
            setError(e.message);
          } finally {
            setBusy(false);
          }
        }}
      >
        {profile.photo && (
          <img className="profile-photo" src={profile.photo} alt="프로필" />
        )}
        <label>
          닉네임
          <input
            required
            maxLength={100}
            value={name}
            onChange={(e) => setName(e.target.value)}
          />
        </label>
        <div className="profile-upload">
          <span id="profile-photo-label">프로필 사진</span>
          <input
            hidden
            aria-labelledby="profile-photo-label"
            ref={fileInput}
            disabled={busy}
            type="file"
            accept="image/png,image/jpeg,image/gif"
            onChange={(e) => setFile(e.target.files[0] || null)}
          />
          <div className="profile-upload-controls">
            <button type="button" className="btn soft small" disabled={busy} onClick={() => fileInput.current?.click()}>사진 선택</button>
            <span className="profile-file-name" role="status">{file ? file.name : "선택한 파일이 없어요"}</span>
          </div>
          <small>PNG, JPEG, GIF · 계속하기를 누르면 저장돼요.</small>
        </div>
        {profile.photo?.startsWith("/api/images/") && (
          <button type="button" className="btn soft" disabled={busy}
            onClick={async () => {
              setBusy(true);
              setError("");
              try {
                await request("/images/profile", { method: "DELETE" });
                setFile(null);
                if (fileInput.current) fileInput.current.value = "";
                await onRefresh();
              } catch (e) {
                setError(e.message);
              } finally {
                setBusy(false);
              }
            }}>
            프로필 사진 삭제
          </button>
        )}
        <ErrorMessage error={error} />
        <button className="btn primary" disabled={busy || !name.trim()}>
          {busy ? "저장 중…" : "계속하기"}
        </button>
        {profile.profileReady && (
          <button type="button" className="btn soft" disabled={busy || loggingOut} onClick={() => navigate("home")}>
            저장하지 않고 워크스페이스로 돌아가기
          </button>
        )}
      </form>
      <div className="profile-account-switch">
        <button className="btn soft small" disabled={loggingOut} onClick={onLogout}>로그아웃하고 다른 계정으로 연결</button>
      </div>
    </main>
  );
}
function RepositoryPicker({ projects, onDone, onLogout, loggingOut, login }) {
  const [items, setItems] = useState([]);
  const [selected, setSelected] = useState([]);
  const [query, setQuery] = useState("");
  const [appliedQuery, setAppliedQuery] = useState("");
  const [page, setPage] = useState(0);
  const [more, setMore] = useState(false);
  const [busy, setBusy] = useState(true);
  const [error, setError] = useState("");
  async function load(next = 1) {
    const searchQuery = next > 1 ? appliedQuery : query.trim();
    setBusy(true);
    setError("");
    try {
      const r = await request(
        "/github/repositories?page=" + next + "&q=" + encodeURIComponent(searchQuery),
      );
      setItems((old) => (next === 1 ? r.items : [...old, ...r.items]));
      setAppliedQuery(searchQuery);
      setPage(next);
      setMore(r.hasMore);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  useEffect(() => {
    load();
  }, []);
  return (
    <main className="narrow">
      <div className="kicker">REPOSITORIES</div>
      <h1>복습할 레포 선택</h1>
      <p>{login} 계정으로 접근 가능한 개인·팀 레포를 선택하세요.</p>
      <button className="btn soft small" disabled={loggingOut} onClick={onLogout}>로그아웃하고 다른 계정으로 연결</button>
      <section className="panel form">
        <details className="repo-dropdown">
          <summary>레포 선택 · {selected.length}개 선택됨</summary>
          <div className="repo-dropdown-menu">
            <form
              className="repo-search"
              onSubmit={(e) => {
                e.preventDefault();
                load();
              }}
            >
              <input
                aria-label="레포 검색"
                type="search"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="소유자 또는 레포명"
              />
              <button className="btn soft small" disabled={busy}>
                검색
              </button>
            </form>
            <div className="repo-results">
              {items.map((r) => {
                const exists = projects.some(
                  (p) => p.repositoryUrl?.replace(/\/+$/, "").toLowerCase() ===
                    `https://github.com/${r.full_name}`.toLowerCase(),
                );
                return (
                  <label className="repo-option" key={r.id}>
                    <input
                      type="checkbox"
                      disabled={exists}
                      checked={exists || selected.some((x) => x.id === r.id)}
                      onChange={() =>
                        setSelected((old) =>
                          old.some((x) => x.id === r.id)
                            ? old.filter((x) => x.id !== r.id)
                            : [...old, r],
                        )
                      }
                    />
                    <div>
                      <b>{r.full_name}</b>
                      <small>{r.description}</small>
                    </div>
                    <span>
                      {exists ? "등록됨" : r.private ? "비공개" : "공개"}
                    </span>
                  </label>
                );
              })}
            </div>
            {more && (
              <button
                className="btn soft small"
                disabled={busy}
                onClick={() => load(page + 1)}
              >
                더 보기
              </button>
            )}
            {!busy && !error && !items.length && (
              <p role="status">
                {appliedQuery
                  ? `‘${appliedQuery}’에 맞는 검색 결과가 없어요. 검색어를 바꾸거나 지운 뒤 다시 검색해보세요.`
                  : "접근 가능한 레포가 없어요. GitHub OAuth 권한과 조직의 앱 접근 승인 상태를 확인한 뒤 새로 불러오세요."}
              </p>
            )}
          </div>
        </details>
        <p className="selected-repos">
          {selected.map((r) => r.full_name).join(", ")}
        </p>
        <button className="btn outline" disabled={busy} onClick={() => load()}>
          목록 새로 불러오기
        </button>
        <ErrorMessage error={error} />
        <button
          className="btn primary"
          disabled={busy || !selected.length || selected.length > 10}
          onClick={async () => {
            setBusy(true);
            setError("");
            try {
              await projectApi.importRepositories(
                  selected.map((r) => ({
                    owner: r.owner.login,
                    name: r.name,
                  })),
              );
              await onDone();
            } catch (e) {
              setError(e.message);
            } finally {
              setBusy(false);
            }
          }}
        >
          {busy ? "불러오는 중…" : selected.length + "개 등록하고 분석하기"}
        </button>
        {selected.length > 10 && <p>한 번에 최대 10개를 등록할 수 있어요.</p>}
        {projects.length > 0 && <a href="#/home">워크스페이스로 돌아가기</a>}
      </section>
    </main>
  );
}
function Jobs({ projects, refresh }) {
  return (
    <main className="narrow">
      <div className="kicker">PROJECT ANALYSIS</div>
      <h1>프로젝트를 분석하고 있어요.</h1>
      <p>다른 화면으로 이동해도 분석은 계속됩니다.</p>
      <div className="panel form">
        {projects.map((p) => (
          <div key={p.id} className="job-row">
            <strong>{p.title}</strong>
            <span>{p.job.stage || "대기"}</span>
            {p.job.status === "RUNNING" && (
              <LoaderCircle className="spin" size={18} />
            )}
            {p.full && <a href={"#/project/" + p.id}>{p.complete ? "완료된 분석 보기" : "완료된 항목 보기"}</a>}
            <AnalysisProgress job={p.job} onRefresh={refresh}/>
            {p.job.status === "FAILED" && (
              <p role="alert">{p.job.error_message}</p>
            )}
          </div>
        ))}
        <a className="btn primary" href="#/home">
          워크스페이스 보기
        </a>
      </div>
    </main>
  );
}
function ProjectCards({ projects, refresh, onError }) {
  const [pending, setPending] = useState("");
  const [filter, setFilter] = useState("전체");
  const [keyword, setKeyword] = useState("");
  const [searchIds, setSearchIds] = useState(null);
  const [searching, setSearching] = useState(false);
  const searchEpoch = useRef(0);
  useEffect(() => () => { searchEpoch.current += 1; }, []);
  function resetSearch() {
    searchEpoch.current += 1;
    setKeyword("");
    setSearchIds(null);
    setSearching(false);
  }
  function changeKeyword(value) {
    searchEpoch.current += 1;
    setKeyword(value);
    setSearchIds(null);
    setSearching(false);
  }
  const visibleProjects = projects.filter((p) =>
    (searchIds === null || searchIds.includes(String(p.id))) &&
    (filter === "전체" || p.type === filter),
  );
  async function search(e) {
    e.preventDefault();
    if (!keyword.trim()) { resetSearch(); return; }
    const epoch = ++searchEpoch.current;
    setSearching(true);
    try {
      const items = await projectApi.list(keyword.trim());
      if (epoch === searchEpoch.current) setSearchIds(items.map((p) => String(p.id)));
    } catch (e) { if (epoch === searchEpoch.current) onError(e.message); }
    finally { if (epoch === searchEpoch.current) setSearching(false); }
  }
  async function remove(p) {
    if (!window.confirm(p.title + " 프로젝트와 분석·메모·이미지를 삭제할까요? 되돌릴 수 없습니다.")) return;
    setPending(p.id);
    try {
      await projectApi.remove(p.id);
      await refresh();
    } catch (e) { onError(e.message); }
    finally { setPending(""); }
  }
  return (
    <main className="wrap">
      <section className="library">
        <div className="section-line">
          <div>
            <div className="kicker">PROJECT LIBRARY</div>
            <h1>프로젝트 라이브러리</h1>
            <p>내 코드와 커밋에서 면접을 준비하세요.</p>
          </div>
          <a className="btn soft" href="#/add">
            <Plus size={17} />
            레포 추가
          </a>
        </div>
        <form className="project-search" onSubmit={search}>
          <input type="search" aria-label="등록한 프로젝트 이름 검색" placeholder="프로젝트 이름 검색"
            value={keyword} onChange={(e) => changeKeyword(e.target.value)} />
          <button className="btn soft small" disabled={searching}>{searching ? "검색 중…" : "검색"}</button>
          {(searchIds !== null || searching) && <button type="button" className="btn soft small" onClick={resetSearch}>전체 보기</button>}
        </form>
        <div className="filter-row">
          <div className="seg">
            {["전체", "개인", "팀"].map((f) => (
              <button
                key={f}
                aria-pressed={filter === f}
                onClick={() => setFilter(f)}
              >
                {f}
              </button>
            ))}
          </div>
          <span aria-live="polite">{visibleProjects.length}개 프로젝트</span>
        </div>
        {!searching && visibleProjects.length === 0 && (
          <section className="panel project-empty" role="status">
            <h2>{searchIds !== null
              ? "검색 조건에 맞는 프로젝트가 없어요"
              : filter === "전체" ? "아직 등록한 프로젝트가 없어요" : `등록한 ${filter} 프로젝트가 없어요`}</h2>
            <p>{searchIds !== null ? "검색어를 바꾸거나 전체 프로젝트를 확인해보세요."
              : "레포를 추가하거나 다른 유형의 프로젝트를 확인해보세요."}</p>
            {(searchIds !== null || filter !== "전체") ? (
              <button className="btn soft" onClick={() => { resetSearch(); setFilter("전체"); }}>전체 프로젝트 보기</button>
            ) : <a className="btn primary" href="#/add">레포 추가</a>}
          </section>
        )}
        <div className="cards">
          {visibleProjects.map((p) => (
              <article className="project-card live-project-card" key={p.id}>
                <div className="card-body">
                  <small>
                    {p.owner} / {p.type}
                  </small>
                  <h3>{p.title}</h3>
                  {p.description?.trim() && <p className="project-description">{p.description}</p>}
                  <p className="job-status">
                    {p.job.stage || "대기"}
                    {["RUNNING", "QUEUED"].includes(p.job.status) && (
                      <LoaderCircle size={15} className="spin" />
                    )}
                  </p>
                  {p.job.status === "FAILED" && (
                    <p className="job-error">{p.job.error_message}</p>
                  )}
                  {p.job.sections?.length > 0 && <p className="section-count">{p.job.sections.filter(s=>s.status==="COMPLETED").length} / {p.job.sections.length}개 항목 완료</p>}
                  <div className="card-actions">
                    {p.full && (
                      <a
                        className="btn primary small"
                        href={"#/project/" + p.id}
                      >
                        {p.complete ? "분석 보기" : "항목별 분석 보기"}
                      </a>
                    )}
                    {p.complete && (
                      <a
                        className="btn soft small"
                        href={"/api/projects/" + p.id + "/overview.md"}
                      >
                        <Download size={15} />
                        정리본 다운받기
                      </a>
                    )}
                    {!p.full && <a className="btn primary small" href={"#/project/" + p.id}>프로젝트 보기</a>}
                  </div>
                  <div className="card-footer">
                    <button type="button" className="project-delete" disabled={!!pending || ["RUNNING", "QUEUED"].includes(p.job.status)}
                      aria-label={p.title + " 프로젝트 삭제"}
                      title={["RUNNING", "QUEUED"].includes(p.job.status) ? "분석이 끝난 뒤 삭제할 수 있어요." : "프로젝트 삭제"}
                      onClick={() => remove(p)}>
                      {pending === p.id ? <LoaderCircle size={16} className="spin" /> : <Trash2 size={16} />}
                    </button>
                  </div>
                </div>
              </article>
            ))}
        </div>
      </section>
    </main>
  );
}
function LiveDetail({ project, tab, fileId, rangeId, initialVersion = "", refresh }) {
  const [analysis, setAnalysis] = useState(null);
  const [version, setVersion] = useState(initialVersion);
  const [writings, setWritings] = useState({
    edits: {},
    notes: {},
    revisions: {},
  });
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const [loading, setLoading] = useState(project.full);
  const [starting, setStarting] = useState(false);
  const [commitTitles, setCommitTitles] = useState({});
  const commitRequests = useRef(new Map());
  const currentJob = project.job || {};
  const analysing = starting || ["QUEUED", "RUNNING"].includes(currentJob.status);
  const showCurrentProgress = currentJob.id !== analysis?.jobId
    && ["QUEUED", "RUNNING", "FAILED"].includes(currentJob.status);
  const saveState = useRef({ epoch: 0, busy: false });
  useEffect(() => {
    let active = true;
    for (const sha of new Set((analysis?.versions || []).map(v => v.commit_sha).filter(Boolean))) {
      if (!commitRequests.current.has(sha)) {
        commitRequests.current.set(sha, request(`/projects/${project.id}/commits/${encodeURIComponent(sha)}`)
          .then(result => result.title).catch(() => ""));
      }
      commitRequests.current.get(sha).then(title => {
        if (active) setCommitTitles(old => old[sha] === title ? old : { ...old, [sha]: title });
      });
    }
    return () => { active = false; };
  }, [analysis?.versions, project.id]);
  useEffect(() => {
    let active = true;
    setAnalysis(null);
    setError("");
    setLoading(project.full);
    let done = false, inFlight = false;
    async function load() {
    if (!project.full) return;
    if(inFlight) return;
    inFlight = true;
    const epoch = saveState.current.epoch;
    return request(
      "/projects/" +
        project.id +
        "/overview" +
        (version ? "?version=" + version : ""),
    )
      .then((response) => {
        if (!active) return;
        const next = adaptAnalysis(response, project.id);
        const values = { edits: {}, notes: {}, revisions: {} };
        response.writings.forEach((w) => {
          const key = project.id + "/" + w.feature_id;
          if (w.body !== null) values.edits[key] = w.body;
          if (w.note !== null) values.notes[key] = w.note;
          values.revisions[key] = w.revision;
        });
        if(epoch === saveState.current.epoch && !saveState.current.busy) setWritings(values);
        done = response.complete !== false;
        setError("");
        setAnalysis(next);
      })
      .catch((e) => {
        if (active) setError(e.message);
      }).finally(() => { inFlight = false; if (active) setLoading(false); });
    }
    load();
    const timer = setInterval(() => { if (!done) load(); }, 5000);
    return () => { active=false; clearInterval(timer); };
  }, [project.id, project.full, version, currentJob.id, currentJob.status]);
  async function analyse() {
    if (analysing || saving || !confirmLeave()) return;
    setStarting(true);
    setError("");
    try {
      await request("/projects/" + project.id + "/analyses", { method: "POST" });
      await refresh();
      navigate("project/" + project.id);
    } catch (e) {
      setError(e.message);
    } finally {
      setStarting(false);
    }
  }
  async function save(group, key, value) {
    if (saveState.current.busy) throw new Error("저장 중입니다.");
    saveState.current = { epoch: saveState.current.epoch + 1, busy: true };
    setSaving(true);
    try {
      const featureId = key.slice(project.id.length + 1);
      const result = await request(
        "/projects/" +
          project.id +
          "/features/" +
          encodeURIComponent(featureId) +
          (group === "notes" ? "/note" : ""),
        {
          method: group === "notes" ? "PUT" : "PATCH",
          body: JSON.stringify({
            analysisId: analysis.id,
            value,
            revision: writings.revisions[key] || 0,
          }),
        },
      );
      setWritings((old) => ({
        ...old,
        [group]: { ...old[group], [key]: value },
        revisions: { ...old.revisions, [key]: result.revision },
      }));
    } finally {
      saveState.current = { epoch: saveState.current.epoch + 1, busy: false };
      setSaving(false);
    }
  }
  function versionLabel(item) {
    const sameCommit = analysis.versions.filter(v => v.commit_sha === item.commit_sha);
    const run = sameCommit.length > 1
      ? ` · 분석 ${sameCommit.length - sameCommit.findIndex(v => v.id === item.id)}` : "";
    return `${commitTitles[item.commit_sha] || "커밋"} · ${item.commit_sha.slice(0, 7)}${run}${item.complete ? "" : " · 미완료"}`;
  }
  return (
    <>
      {!project.full && <main className="wrap project-analysis-heading">
        <div className="kicker">PROJECT ANALYSIS</div>
        <h1>{project.title}</h1>
        <p>{project.description}</p>
      </main>}
      <div className="wrap version-bar">
        <label>
          분석 버전
          <select
            disabled={!analysis || saving}
            value={version || analysis?.id || ""}
            onChange={(e) => { if (confirmLeave()) setVersion(e.target.value); }}
          >
            {analysis?.versions.map((v) => (
              <option key={v.id} value={v.id}>
                {versionLabel(v)}
              </option>
            ))}
          </select>
        </label>
        {analysis?.complete && (
          <a
            className="btn soft small"
            href={
              "/api/projects/" +
              project.id +
              "/overview.md?version=" +
              analysis.id
            }
          >
            이 버전 정리본 다운로드
          </a>
        )}
        <button type="button" className="btn soft small" disabled={analysing || saving} onClick={analyse}>
          {analysing ? <LoaderCircle size={15} className="spin" /> : <RefreshCw size={15} />}
          {analysing ? "분석 진행 중…" : "최신 코드로 재분석"}
        </button>
      </div>
      <div className="wrap">
        <ErrorMessage error={error} />
        {!analysis && currentJob.status === "FAILED" && <p className="warning" role="alert">{currentJob.error_message || "분석을 완료하지 못했어요. 다시 분석해주세요."}</p>}
        {showCurrentProgress && <AnalysisProgress job={currentJob} onRefresh={refresh}/>}
        {analysis && <AnalysisProgress job={analysis.job || {id:analysis.jobId,status:analysis.complete?"COMPLETED":"FAILED"}} sections={analysis.sections} onRefresh={refresh}/>}
      </div>
      {analysis ? (
        <Detail
          key={analysis.id}
          p={project}
          analysis={analysis}
          tab={tab}
          fileId={fileId}
          rangeId={rangeId}
          state={writings}
          onSaveWriting={save}
          notify={() => {}}
        />
      ) : (
        !error && (
          <main className="narrow">
            {(analysing || loading) && <LoaderCircle className="spin" />}
            {loading ? "분석 내용을 불러오는 중…" : analysing ? currentJob.stage || "분석 내용을 불러오는 중…" : "아직 분석 결과가 없어요. 최신 코드로 분석을 시작해주세요."}
          </main>
        )
      )}
    </>
  );
}

function Notes() {
  const [notes, setNotes] = useState([]);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  useEffect(() => {
    let active = true;
    request("/notes")
      .then((items) => { if (active) setNotes(items); })
      .catch((e) => { if (active) setError(e.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);
  return (
    <main className="narrow">
      <h1>면접 메모</h1>
      <p>프로젝트별 분석 버전에 남긴 내 기록을 다시 읽어보세요.</p>
      {loading && <p role="status">메모를 불러오는 중이에요…</p>}
      <ErrorMessage error={error} />
      {notes.map((note) => (
        <section
          className="panel"
          key={note.analysis_id + "/" + note.feature_id}
        >
          <h2>{note.repo_name}</h2>
          <small>기준 커밋 {note.commit_sha.slice(0, 7)}</small>
          <p className="preserve">{note.note}</p>
          <a
            href={
              "#/project/" +
              note.project_id +
              "/feature/" +
              note.feature_id +
              "?version=" +
              note.analysis_id
            }
          >
            작성한 분석 버전 열기
          </a>
        </section>
      ))}
      {!loading && !notes.length && !error && (
        <section className="panel notes-empty">
          <h2>아직 작성한 메모가 없어요</h2>
          <p>프로젝트의 기능 심화 분석에서 ‘면접 메모’를 작성해보세요. 저장한 메모를 여기에서 모아볼 수 있어요.</p>
          <a className="btn primary" href="#/home">프로젝트 보러 가기</a>
        </section>
      )}
    </main>
  );
}

export default function LiveApp() {
  const route = useRoute();
  const [routePath, query] = route.split("?");
  const [page, id, tab, fileId, rangeId] = routePath.split("/");
  const requestedVersion =
    new URLSearchParams(query || "").get("version") || "";
  const [profile, setProfile] = useState(null);
  const [loggingOut, setLoggingOut] = useState(false);
  async function logout() {
    if (loggingOut || !confirmLeave()) return;
    setLoggingOut(true);
    try {
      await request("/logout", {method: "POST"});
      // A new page clears in-memory CSRF, profile, repository and analysis state together.
      window.location.replace("/#/setup");
      window.location.reload();
    } catch (e) {
      setError(e.message);
      setLoggingOut(false);
    }
  }
  const [projects, setProjects] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  async function refresh() {
    const me = await request("/me");
    setProfile(me.authenticated ? me.profile : null);
    if (me.authenticated) setProjects(await request("/workspace/projects"));
    else setProjects([]);
  }
  useEffect(() => {
    refresh()
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, []);
  useEffect(() => {
    if (!profile?.profileReady) return;
    let active = true;
    const t = setInterval(
      () =>
        request("/workspace/projects")
          .then((p) => {
            if (active) setProjects(p);
          })
          .catch((e) => {
            if (active) setError(e.message);
          }),
      5000,
    );
    return () => {
      active = false;
      clearInterval(t);
    };
  }, [profile?.id, profile?.profileReady]);
  const effective = !profile
    ? "setup"
    : !profile.profileReady
      ? "profile"
      : !projects.length
        ? "select"
        : page;
  const project = projects.find((p) => p.id === id);
  let content;
  if (loading)
    content = (
      <main className="narrow">
        <LoaderCircle className="spin" />
        연결 정보를 확인하고 있어요.
      </main>
    );
  else if (!profile) content = <Login />;
  else if (!profile.profileReady || page === "setup")
    content = (
      <Profile
        onRefresh={refresh}
        profile={profile}
        onLogout={logout}
        loggingOut={loggingOut}
        onDone={async () => {
          await refresh();
          navigate(projects.length ? "home" : "select");
        }}
      />
    );
  else if (["select", "add"].includes(effective))
    content = (
      <RepositoryPicker
        key={effective}
        login={profile.login}
        onLogout={logout}
        loggingOut={loggingOut}
        projects={projects}
        onDone={async () => {
          await refresh();
          navigate("jobs");
        }}
      />
    );
  else if (page === "jobs") content = <Jobs projects={projects} refresh={refresh} />;
  else if (page === "project" && project)
    content = (
      <LiveDetail
        key={id + requestedVersion}
        project={project}
        tab={tab}
        fileId={fileId}
        rangeId={rangeId}
        initialVersion={requestedVersion}
        refresh={refresh}
      />
    );
  else if (page === "project")
    content = <Jobs projects={project ? [project] : projects} refresh={refresh} />;
  else if (page === "notes") content = <Notes />;
  else
    content = (
      <ProjectCards projects={projects} refresh={refresh} onError={setError} />
    );
  return (
    <>
      <Header
        page={effective === "profile" ? "setup" : effective}
        profile={profile}
        onLogout={profile ? logout : undefined}
        loggingOut={loggingOut}
      />
      {error && (
        <div className="wrap">
          <ErrorMessage error={error} />
          <button
            className="btn soft small"
            onClick={() => {
              setError("");
              refresh().catch((e) => setError(e.message));
            }}
          >
            다시 연결
          </button>
        </div>
      )}
      {content}
      <footer>
        <div className="wrap">
          <Brand
            staticBrand={["setup", "profile", "select", "add"].includes(
              effective,
            )}
          />
          <span>프로젝트 복습 워크스페이스</span>
        </div>
      </footer>
    </>
  );
}
