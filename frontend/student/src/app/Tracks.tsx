import { useEffect, useState } from 'react'
import { ArrowLeft, ArrowRight, CheckCircle2, ClipboardCheck, Route, Trophy } from 'lucide-react'
import { Button } from '@atoms'
import * as api from '@api'
import { loadProgress, loadResults, normalizeAnswer, normalizeQuestions, saveProgress, saveResult, summarize } from './trackData'
import type { Alternativa, Aluno, TrackQuestion, TrackResult, Trilha } from '@/types/student'

type View = 'tracks' | 'results'

export function Tracks({ token, memberId, view, onViewChange }: { token: string; memberId?: string; view: View; onViewChange: (view: View) => void }) {
  const [student, setStudent] = useState<Aluno | null>(null)
  const [results, setResults] = useState<TrackResult[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [running, setRunning] = useState(false)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    api.ownStudent(token, memberId, controller.signal)
      .then((found) => { if (!controller.signal.aborted) { setStudent(found); setResults(found ? loadResults(found.id) : []) } })
      .catch((reason: unknown) => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'Não foi possível carregar suas trilhas.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [token, memberId, version])

  if (loading) return <p role="status">Carregando suas trilhas…</p>
  if (error) return <div className="feedback error" role="alert"><p>{error}</p><Button className="mt-3" onClick={() => setVersion((value) => value + 1)}>Tentar novamente</Button></div>
  if (!student) return <div className="empty-state"><Route size={32} /><h3>Seu cadastro ainda não está pronto</h3><p>Quando a escola vincular sua conta a um aluno, suas trilhas aparecerão aqui.</p></div>

  const track = student.trilha
  const done = track ? results.find((result) => result.trackId === track.id) : undefined
  // Atualiza o histórico e o total de pontos sem fechar a trilha que está aberta.
  const refresh = () => { setResults(loadResults(student.id)); void api.ownStudent(token, memberId).then(setStudent).catch(() => undefined) }

  if (view === 'results') return <ResultsView student={student} results={results} onOpenTracks={() => onViewChange('tracks')} />
  if (running && track) return <TrackRun token={token} memberId={memberId} studentId={student.id} startPoints={student.pontos} track={track} onExit={() => setRunning(false)} onFinished={refresh} onShowResults={() => { setRunning(false); onViewChange('results') }} />

  const sent = track ? loadProgress(student.id, track.id, student.pontos).answers.length : 0
  return <section className="grid gap-5">
    <div className="section-heading"><div><p className="eyebrow">SEU CAMINHO DE APRENDIZAGEM</p><h2>Minhas trilhas</h2></div><span className="count-badge">{track && !done ? 1 : 0} ativa</span></div>
    {track ? <article className="panel track-card">
      <span className="activity-icon">{done ? <CheckCircle2 size={22} /> : <Route size={22} />}</span>
      <div className="grid gap-1"><span className="eyebrow">{done ? 'TRILHA CONCLUÍDA' : 'TRILHA ATIVA'}</span><h3 className="text-lg font-bold">{track.nome}</h3>
        <p className="text-sm text-muted">{done ? `Você acertou ${done.correct ?? '—'} de ${done.total} questões.` : sent ? `${sent} ${sent === 1 ? 'resposta enviada' : 'respostas enviadas'} até agora.` : 'Responda às questões preparadas pelo seu professor.'}</p></div>
      {done ? <Button onClick={() => onViewChange('results')}>Ver resultado<ArrowRight size={16} /></Button> : <Button onClick={() => setRunning(true)}>{sent ? 'Continuar trilha' : 'Começar trilha'}<ArrowRight size={16} /></Button>}
    </article> : <div className="empty-state"><Route size={32} /><h3>Nenhuma trilha ativa</h3><p>Seu professor ainda não vinculou uma trilha ao seu cadastro.</p></div>}
  </section>
}

function ResultsView({ student, results, onOpenTracks }: { student: Aluno; results: TrackResult[]; onOpenTracks: () => void }) {
  return <section className="grid gap-5">
    <div className="section-heading"><div><p className="eyebrow">O QUE VOCÊ JÁ CONQUISTOU</p><h2>Meus resultados</h2></div><span className="count-badge"><Trophy size={13} className="inline mr-1" />{student.pontos} pontos no total</span></div>
    {results.length ? <div className="grid gap-4 md:grid-cols-2">{results.map((result) => <article className="panel grid gap-3" key={result.trackId}>
      <span className="eyebrow">{new Date(result.finishedAt).toLocaleDateString('pt-BR')}</span><h3 className="text-lg font-bold">{result.trackName}</h3>
      <div className="result-stats"><Stat label="Acertos" value={result.correct === null ? '—' : `${result.correct} / ${result.total}`} /><Stat label="Pontos" value={result.points === null ? '—' : String(result.points)} /></div>
    </article>)}</div> : <div className="empty-state"><ClipboardCheck size={32} /><h3>Ainda não há resultados</h3><p>Conclua uma trilha para ver seus acertos e pontos aqui.</p><Button onClick={onOpenTracks}>Ir para minhas trilhas</Button></div>}
  </section>
}

function Stat({ label, value }: { label: string; value: string }) {
  return <div className="result-stat"><strong>{value}</strong><span>{label}</span></div>
}

function TrackRun({ token, memberId, studentId, startPoints, track, onExit, onFinished, onShowResults }: { token: string; memberId?: string; studentId: number; startPoints: number; track: Trilha; onExit: () => void; onFinished: () => void; onShowResults: () => void }) {
  const [questions, setQuestions] = useState<TrackQuestion[]>([])
  const [loaded, setLoaded] = useState(false)
  const [error, setError] = useState('')
  const [progress, setProgress] = useState(() => loadProgress(studentId, track.id, startPoints))
  const [selected, setSelected] = useState<Record<string, Alternativa>>({})
  const [sending, setSending] = useState('')
  const [result, setResult] = useState<TrackResult | null>(() => loadResults(studentId).find((item) => item.trackId === track.id) ?? null)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoaded(false); setError('')
    api.trackQuestions(token, track.id, controller.signal).then((raw) => {
      if (controller.signal.aborted) return
      const { questions: items, received } = normalizeQuestions(raw)
      if (received > 0 && !items.length) throw new Error('As questões desta trilha chegaram em um formato inesperado.')
      setQuestions(items); setLoaded(true)
    }).catch((reason: unknown) => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'Não foi possível carregar as questões.') })
    return () => controller.abort()
  }, [token, track.id, version])

  const answerOf = (question: TrackQuestion) => progress.answers.find((answer) => answer.questionId === String(question.id))
  const answered = questions.filter((question) => answerOf(question)).length
  const finished = loaded && questions.length > 0 && answered === questions.length

  // Ao responder a última questão, fecha a trilha e guarda acertos e pontos.
  useEffect(() => {
    if (!finished || result) return
    let alive = true
    void (async () => {
      let gained: number | null = null
      try { const fresh = await api.ownStudent(token, memberId); if (fresh) gained = Math.max(0, fresh.pontos - progress.basePoints) } catch { /* Sem o total do servidor, os pontos dependem da resposta de cada questão. */ }
      if (!alive) return
      const closed = summarize(track.id, track.nome, questions.length, progress.answers, gained)
      saveResult(studentId, closed); setResult(closed); onFinished()
    })()
    return () => { alive = false }
  }, [finished])

  async function submit(question: TrackQuestion) {
    const key = String(question.id), chosen = selected[key]
    if (!chosen) return
    setSending(key); setError('')
    try {
      const raw = await api.sendTrackAnswer(token, { alunoId: studentId, questaoId: question.id, alternativa: chosen })
      const answer = normalizeAnswer(raw, question.id, chosen)
      const next = { ...progress, answers: [...progress.answers.filter((item) => item.questionId !== answer.questionId), answer] }
      setProgress(next); saveProgress(studentId, track.id, next)
    } catch (reason) {
      const message = reason instanceof Error ? reason.message : ''
      if (/já foi respondida/i.test(message)) {
        // O servidor já tem uma resposta desta questão (outro aparelho ou sessão); segue sem o resultado dela.
        const next = { ...progress, answers: [...progress.answers.filter((item) => item.questionId !== key), { questionId: key, chosen, previous: true }] }
        setProgress(next); saveProgress(studentId, track.id, next)
      } else setError(message || 'Não foi possível enviar a resposta.')
    }
    finally { setSending('') }
  }

  return <section className="grid gap-5">
    <div className="flex flex-wrap items-center justify-between gap-3"><div><p className="eyebrow">TRILHA</p><h1 className="text-2xl font-bold mt-2">{track.nome}</h1></div><Button disabled={!!sending} onClick={onExit}><ArrowLeft size={16} /> Voltar</Button></div>
    {error && <div role="alert" className="feedback error"><p>{error}</p>{!loaded && <Button className="mt-3" onClick={() => setVersion((value) => value + 1)}>Tentar novamente</Button>}</div>}
    {!loaded ? !error && <p role="status">Preparando as questões…</p> : !questions.length ? <div className="empty-state"><Route size={32} /><h3>Esta trilha ainda não tem questões</h3><p>Seu professor ainda não publicou questões para esta trilha.</p></div> : <>
      <div className="panel"><div className="flex flex-wrap justify-between gap-3 text-sm font-semibold"><span>{answered} de {questions.length} questões respondidas</span></div><progress className="journey-progress" value={answered} max={questions.length} aria-label="Progresso da trilha" /></div>
      {result && <div className="panel grid gap-4 text-center justify-items-center"><span className="stat-icon !w-16 !h-16"><Trophy size={34} /></span><h2 className="text-2xl font-bold">Trilha concluída! 🎉</h2>
        <div className="result-stats"><Stat label="Acertos" value={result.correct === null ? '—' : `${result.correct} de ${result.total}`} /><Stat label="Pontos" value={result.points === null ? '—' : String(result.points)} /></div>
        {result.correct === null && <p className="text-sm text-muted">Suas respostas foram enviadas. O servidor ainda não informou quais estavam corretas.</p>}
        <div className="flex flex-wrap justify-center gap-2"><Button onClick={onShowResults}><ClipboardCheck size={17} /> Ver meus resultados</Button><Button onClick={onExit}>Voltar às trilhas</Button></div></div>}
      {questions.map((question, index) => {
        const key = String(question.id), given = answerOf(question), choice = given?.chosen ?? selected[key]
        return <article className="panel track-question" key={key}>
          <span className="eyebrow">QUESTÃO {index + 1}{question.points !== undefined && ` · ${question.points} pontos`}</span><p className="whitespace-pre-wrap leading-relaxed">{question.prompt}</p>
          <div className="grid gap-3" role="radiogroup" aria-label={`Alternativas da questão ${index + 1}`}>{question.options.map((option) => {
            const state = !given ? '' : given.correctLetter === option.letter || (given.chosen === option.letter && given.correct) ? 'correct' : given.chosen === option.letter && given.correct === false ? 'wrong' : ''
            return <button key={option.letter} type="button" role="radio" aria-checked={choice === option.letter} disabled={!!given || !!sending} className={`alt-option ${state}`} onClick={() => setSelected((current) => ({ ...current, [key]: option.letter }))}><strong className="alt-letter">{option.letter}</strong><span>{option.text}</span></button>
          })}</div>
          {given ? <p className="feedback" role="status">{given.previous ? 'Esta questão já tinha sido respondida antes; o resultado dela não está disponível aqui.' : given.correct === undefined ? 'Resposta enviada.' : given.correct ? 'Resposta correta! ✨' : given.correctLetter ? `A alternativa correta é ${given.correctLetter}.` : 'Resposta incorreta.'}{given.points !== undefined && ` Você ganhou ${given.points} pontos.`}</p>
            : <Button disabled={!choice || !!sending} onClick={() => void submit(question)}>{sending === key ? 'Enviando…' : 'Confirmar resposta'}</Button>}
        </article>
      })}
    </>}
  </section>
}
