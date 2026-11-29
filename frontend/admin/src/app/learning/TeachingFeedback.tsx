import { useEffect, useRef, useState } from 'react'
import { request } from '@api/client'

interface Area { content: string; skill: string; total: number; correct: number; errorRate: number; affectedStudents: number; scope: 'turma' | 'individual' | 'consolidado'; recommendation: string }
interface Feedback { provider: 'gemini' | 'local'; notice: string; analysis: string; total: number; correct: number; studentsWithAnswers: number; completedAssignments: number; areas: Area[]; students: { studentId: number; name: string; total: number; correct: number; grade: number; areas: Area[] }[] }
interface Assignment { id: string; assessmentId?: string; title?: string; courseId: string; classId: string }
export function TeachingFeedback({ token, courseId, classId, revision }: { token: string; courseId: string; classId: string; revision?: number }) {
  const [data, setData] = useState<Feedback | null>(null)
  const [assessments, setAssessments] = useState<Assignment[]>([])
  const [assessmentId, setAssessmentId] = useState('')
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const [reload, setReload] = useState(0)
  const [automatic, setAutomatic] = useState(true)
  const completed = useRef('')
  const active = useRef(true)
  useEffect(() => { active.current = true; return () => { active.current = false } }, [])
  useEffect(() => { setAssessmentId(''); completed.current = '' }, [courseId, classId])
  useEffect(() => { completed.current = '' }, [assessmentId])
  useEffect(() => {
    const controller = new AbortController()
    void request('/gamification/extras', { signal: controller.signal }, token).then(response => response.json()).then((items: Assignment[]) => { if (!controller.signal.aborted) setAssessments(items.filter(item => item.courseId === courseId && item.classId === classId)) }).catch(() => { /* O relatório geral continua disponível sem a lista de avaliações. */ })
    return () => controller.abort()
  }, [token, courseId, classId, revision, reload])
  useEffect(() => {
    if (!courseId || !classId) return
    const controller = new AbortController()
    let inFlight = false
    setData(null); setError('')
    async function refresh() {
      if (inFlight || document.visibilityState === 'hidden') return
      inFlight = true
      try {
        const query = new URLSearchParams({ courseId, classId, ...(assessmentId ? { assessmentId } : {}) })
        const value = await (await request(`/teaching/ai/feedback?${query}`, { signal: controller.signal }, token)).json() as Feedback
        if (controller.signal.aborted) return
        setData(previous => previous?.provider === 'gemini' && previous.total === value.total ? previous : value)
        const fingerprint = String(value.completedAssignments)
        if (automatic && value.completedAssignments > 0 && value.total > 0 && completed.current !== fingerprint) {
          completed.current = fingerprint
          const enhanced = await (await request('/teaching/ai/feedback', { method: 'POST', signal: controller.signal, body: JSON.stringify({ courseId, classId, assessmentId }) }, token)).json() as Feedback
          if (!controller.signal.aborted) setData(enhanced)
        }
      } catch { if (!controller.signal.aborted) setError('Não foi possível atualizar o feedback. Tente novamente.') }
      finally { inFlight = false }
    }
    void refresh()
    const interval = window.setInterval(() => void refresh(), 30000)
    return () => { controller.abort(); window.clearInterval(interval) }
  }, [token, courseId, classId, assessmentId, revision, reload, automatic])
  async function generate() {
    setPending(true); setError('')
    try { const value = await (await request('/teaching/ai/feedback', { method: 'POST', body: JSON.stringify({ courseId, classId, assessmentId }) }, token)).json() as Feedback; if (active.current) setData(value) }
    catch { if (active.current) setError('Não foi possível solicitar a interpretação. Os indicadores locais continuam disponíveis.') }
    finally { if (active.current) setPending(false) }
  }
  const options = [...new Map(assessments.map(item => [item.assessmentId ?? item.id, item])).entries()]
  return <section className="rounded border bg-[var(--surface)] p-5 grid gap-4" aria-labelledby="feedback-title">
    <div><h2 id="feedback-title" className="text-xl font-semibold">Feedback das avaliações</h2><p className="text-sm text-[var(--muted)]">Respostas individuais e padrões da turma, atualizados automaticamente enquanto esta tela estiver aberta.</p></div>
    <label className="grid gap-1 text-sm">Avaliação<select className="workspace-input" value={assessmentId} onChange={event => setAssessmentId(event.target.value)}><option value="">Todas as atividades, simulados e quizzes</option>{options.map(([id, item]) => <option value={id} key={id}>{item.title ?? 'Atividade'}</option>)}</select></label>
    <label className="flex gap-2 text-sm"><input type="checkbox" checked={automatic} onChange={event => setAutomatic(event.target.checked)} />Acrescentar interpretação Gemini ao detectar avaliações concluídas</label>
    <div className="flex flex-wrap gap-3"><button className="workspace-button" disabled={pending || !data?.total} onClick={() => void generate()}>{pending ? 'Analisando…' : 'Interpretar com Gemini'}</button><button className="workspace-button workspace-button-secondary" onClick={() => setReload(value => value + 1)}>Atualizar feedback</button></div>
    {error && <p role="alert">{error}</p>}
    {!data && !error && <p role="status">Preparando feedback pedagógico…</p>}
    {data && <><p className="text-sm">{data.total} respostas · {data.correct} acertos · {data.studentsWithAnswers} alunos com respostas · {data.completedAssignments} entregas concluídas</p><p className="text-sm font-medium">{data.provider === 'gemini' ? 'Interpretação com Gemini' : 'Análise local'} · {data.notice}</p><p className="whitespace-pre-wrap">{data.analysis}</p>
      <div className="grid gap-3">{data.areas.map(area => <article className="rounded border p-3" key={JSON.stringify([area.content, area.skill])}><strong>{area.content} · {area.skill}</strong><p>{Math.round(area.errorRate * 100)}% de erro · {area.affectedStudents} alunos com erros · {area.scope === 'turma' ? 'Padrão observado na turma' : area.scope === 'individual' ? 'Acompanhamento individual' : 'Aprendizagem consolidada neste recorte'}</p><p className="text-sm">{area.recommendation}</p></article>)}</div>
      <details><summary className="cursor-pointer font-semibold">Feedback individual · visível apenas à equipe autorizada</summary><div className="grid gap-3 mt-3">{data.students.map((student, index) => <article key={student.studentId} className="rounded border p-3"><h3 className="font-semibold">Estudante {index + 1} · {student.name}</h3><p>Nota {student.grade.toFixed(1)} / 10 · {student.correct}/{student.total} acertos</p>{student.areas.filter(area => area.correct < area.total).map(area => <p key={JSON.stringify([area.content, area.skill])}>{area.content} · {area.skill}: {area.total - area.correct} erros em {area.total} respostas. {area.recommendation}</p>)}</article>)}</div></details>
      <p className="text-xs text-[var(--muted)]">A IA recebe pseudônimos e indicadores, sem nomes, e-mails, gabaritos ou notas de colegas expostos aos alunos. Interpretações devem ser revisadas pelo professor; limites da cota geram uma análise local.</p></>}
  </section>
}
