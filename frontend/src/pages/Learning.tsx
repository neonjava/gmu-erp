import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api, ApiError } from '../api';
import { fmtDate, useData } from '../hooks';
import { useFeedback } from '../ui/feedback';

type Note = { id: number; title: string; fileName: string; size: number; uploadedAt: string; courseCode: string; courseName: string };
type QuizRow = { id: number; title: string; courseCode: string; courseName: string; createdAt: string; total: number; score: number | null; takenAt: string | null };
type Question = { id: number; number: number; type: 'MCQ' | 'FILL' | 'MATCH' | 'SHORT'; typeLabel: string; prompt: string; options: string[] | null;
  correct: string | null; given: string | null; right: boolean | null };
type QuizDetail = { id: number; title: string; courseCode: string; courseName: string; total: number; score: number | null; matchChoices: string[]; questions: Question[] };

const size = (b: number) => (b >= 1048576 ? `${(b / 1048576).toFixed(1)} MB` : `${Math.max(1, Math.round(b / 1024))} KB`);
const day = (iso: string) => fmtDate(iso, { day: '2-digit', month: 'short', year: 'numeric' });
const LETTERS = 'ABCD';

// ---------- Notes ----------

export function Notes() {
  const { data } = useData<Note[]>('/api/student/notes');
  const [open, setOpen] = useState<Note | null>(null);
  const url = (n: Note) => `/api/student/notes/${n.id}/file`;

  return (
    <main className="container">
      <div className="page-head"><div><h1>Notes</h1><div className="muted">PDF notes from your faculty, for the courses you are registered in</div></div></div>

      {open && (
        <section className="reader" aria-label={open.title}>
          <header>
            <div><b>{open.title}</b><small>{open.courseCode} · {open.courseName}</small></div>
            <div className="reader-actions">
              <a className="btn small" href={url(open)} target="_blank" rel="noopener noreferrer">Open in new tab</a>
              <button className="small" onClick={() => setOpen(null)}>Close</button>
            </div>
          </header>
          <iframe key={open.id} title={open.title} src={url(open)} />
          <p className="muted small">If the PDF does not show here, as on some phones, use Open in new tab.</p>
        </section>
      )}

      {data && !data.length && <p className="muted">No notes yet. Your faculty will upload them here, and only for courses you have registered.</p>}
      {data && !!data.length && (
        <div className="table-wrap"><table>
          <thead><tr><th>Title</th><th>Course</th><th>Uploaded</th><th className="num">Size</th><th /></tr></thead>
          <tbody>{data.map(n => (
            <tr key={n.id} className={open?.id === n.id ? 'pick on' : 'pick'} onClick={() => setOpen(n)}>
              <td data-title><b>{n.title}</b></td>
              <td data-label="Course">{n.courseCode} <span className="muted small">{n.courseName}</span></td>
              <td data-label="Uploaded">{day(n.uploadedAt)}</td>
              <td className="num" data-label="Size">{size(n.size)}</td>
              <td className="num" data-wide data-actions onClick={e => e.stopPropagation()}>
                <button className="small primary" onClick={() => { setOpen(n); window.scrollTo({ top: 0, behavior: 'smooth' }); }}>Read</button>
              </td>
            </tr>))}
          </tbody>
        </table></div>
      )}
    </main>
  );
}

// ---------- Quizzes ----------

export function Quizzes() {
  const { data } = useData<QuizRow[]>('/api/student/quizzes');
  return (
    <main className="container">
      <div className="page-head"><div><h1>Quizzes</h1><div className="muted">20 questions, one mark each. You get one attempt and see your score straight away.</div></div></div>
      {data && !data.length && <p className="muted">No quizzes yet for your courses.</p>}
      {data && !!data.length && (
        <div className="table-wrap"><table>
          <thead><tr><th>Quiz</th><th>Course</th><th>Status</th><th /></tr></thead>
          <tbody>{data.map(q => (
            <tr key={q.id}>
              <td data-title><b>{q.title}</b></td>
              <td data-label="Course">{q.courseCode} <span className="muted small">{q.courseName}</span></td>
              <td data-label="Status">{q.score === null ? <span className="tag">Not taken</span> : <span className="tag ok">Score {q.score} / {q.total}</span>}</td>
              <td className="num" data-wide data-actions>
                <Link className={'btn small' + (q.score === null ? ' primary' : '')} to={`/student/quizzes/${q.id}`}>{q.score === null ? 'Start' : 'Review'}</Link>
              </td>
            </tr>))}
          </tbody>
        </table></div>
      )}
    </main>
  );
}

const GROUPS: { type: Question['type']; title: string; hint: string }[] = [
  { type: 'MCQ', title: 'Multiple choice', hint: 'Pick one option.' },
  { type: 'FILL', title: 'Fill in the blank', hint: 'Type the missing word or words.' },
  { type: 'MATCH', title: 'Match the following', hint: 'Pick the item on the right that goes with each item on the left.' },
  { type: 'SHORT', title: 'One-mark questions', hint: 'Answer in a few words.' },
];

export function QuizPlay() {
  const { id } = useParams();
  const { data, error } = useData<QuizDetail>(`/api/student/quizzes/${id}`);
  const { notify, confirm } = useFeedback();
  const [answers, setAnswers] = useState<Record<number, string>>({});
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<QuizDetail | null>(null);
  const quiz = result ?? data;

  if (error) return <main className="container"><p className="muted">{error.message}</p><Link className="btn" to="/student/quizzes">Back to quizzes</Link></main>;
  if (!quiz) return <main className="container" />;
  const done = quiz.score !== null;
  const set = (qid: number, v: string) => setAnswers(a => ({ ...a, [qid]: v }));

  async function submit() {
    const left = quiz!.questions.filter(q => !(answers[q.id] ?? '').trim()).length;
    const ok = await confirm({ text: left ? `${left} question${left === 1 ? ' is' : 's are'} still empty and will score zero. Submit anyway? You cannot retake the quiz.` : 'Submit your answers? You cannot retake the quiz.', ok: 'Submit' });
    if (!ok) return;
    setBusy(true);
    try {
      const r = await api<QuizDetail>(`/api/student/quizzes/${id}`, { method: 'POST', body: { answers: Object.fromEntries(Object.entries(answers).map(([k, v]) => [k, v])) } });
      setResult(r); window.scrollTo({ top: 0 });
    } catch (e) { notify(e instanceof ApiError ? e.message : 'Something went wrong', true); }
    finally { setBusy(false); }
  }

  return (
    <main className="container quiz">
      <div className="page-head">
        <div><h1>{quiz.title}</h1><div className="muted">{quiz.courseCode} · {quiz.courseName}</div></div>
        <Link className="btn" to="/student/quizzes">All quizzes</Link>
      </div>

      {done && (
        <div className="score"><b>{quiz.score}</b><span> / {quiz.total}</span><small>Your answers are marked below, with the correct answer for each.</small></div>
      )}

      {GROUPS.map(g => {
        const qs = quiz.questions.filter(q => q.type === g.type);
        return (
          <section key={g.type} className="q-section">
            <h2>{g.title} <span className="muted small">{qs.length} marks</span></h2>
            <div className="muted small">{g.hint}</div>
            {qs.map(q => (
              <div key={q.id} className={'q' + (done ? (q.right ? ' right' : ' wrong') : '')}>
                <div className="q-text"><span className="q-no">{q.number}.</span> {q.prompt}</div>

                {q.type === 'MCQ' && (
                  <div className="q-opts">{q.options!.map((o, i) => (
                    <label key={i} className="q-opt">
                      <input type="radio" name={`q${q.id}`} disabled={done} checked={(done ? q.given : answers[q.id]) === LETTERS[i]} onChange={() => set(q.id, LETTERS[i])} />
                      <span><b>{LETTERS[i]}.</b> {o}</span>
                    </label>))}
                  </div>
                )}
                {(q.type === 'FILL' || q.type === 'SHORT') && (
                  <input className="q-input" disabled={done} maxLength={400} aria-label={`Answer to question ${q.number}`}
                    value={done ? q.given ?? '' : answers[q.id] ?? ''} onChange={e => set(q.id, e.target.value)} placeholder="Your answer" />
                )}
                {q.type === 'MATCH' && (
                  <select className="q-input" disabled={done} aria-label={`Match for question ${q.number}`}
                    value={done ? q.given ?? '' : answers[q.id] ?? ''} onChange={e => set(q.id, e.target.value)}>
                    <option value="">Choose…</option>
                    {quiz.matchChoices.map(c => <option key={c} value={c}>{c}</option>)}
                  </select>
                )}

                {done && (
                  <div className="q-key">
                    {q.right ? <span className="tag ok">Correct</span> : <span className="tag danger">Wrong</span>}
                    {!q.right && <span> Correct answer: <b>{q.type === 'MCQ' ? `${q.correct}. ${q.options![LETTERS.indexOf(q.correct!)]}` : q.correct!.split('|').join(' or ')}</b></span>}
                    {!q.right && !q.given && <span className="muted"> (not answered)</span>}
                  </div>
                )}
              </div>
            ))}
          </section>
        );
      })}

      {!done && <div className="form-actions"><button className="primary" disabled={busy} onClick={submit}>{busy ? 'Marking…' : 'Submit quiz'}</button></div>}
    </main>
  );
}
