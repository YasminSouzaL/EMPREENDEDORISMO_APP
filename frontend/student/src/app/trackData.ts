import type { Alternativa, TrackAnswer, TrackProgress, TrackQuestion, TrackResult } from '@/types/student'

// Funções puras e armazenamento local das trilhas. O backend ainda não expõe
// um endpoint de resultados, então o histórico fica salvo neste navegador.

const letters: Alternativa[] = ['A', 'B', 'C']
const isRecord = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null && !Array.isArray(value)
const text = (value: unknown) => typeof value === 'string' ? value.trim() : typeof value === 'number' ? String(value) : ''
const pick = (source: Record<string, unknown>, keys: string[]) => keys.map((key) => source[key]).find((value) => value !== undefined && value !== null)

export function asLetter(value: unknown): Alternativa | undefined {
  const normalized = text(value).toUpperCase()
  return letters.find((letter) => letter === normalized)
}

function optionText(value: unknown) {
  return isRecord(value) ? text(pick(value, ['texto', 'descricao', 'text', 'enunciado'])) : text(value)
}

/** Aceita alternativas como objeto {A,B,C}, lista ou campos alternativaA/B/C. */
export function normalizeQuestions(raw: unknown): { questions: TrackQuestion[]; received: number } {
  const list = Array.isArray(raw) ? raw : isRecord(raw) && Array.isArray(raw.content) ? raw.content : []
  const questions = list.flatMap((item): TrackQuestion[] => {
    if (!isRecord(item) || (typeof item.id !== 'number' && typeof item.id !== 'string')) return []
    const prompt = text(pick(item, ['enunciado', 'texto', 'pergunta', 'descricao', 'prompt']))
    const source = pick(item, ['alternativas', 'opcoes', 'options'])
    const options = letters.flatMap((letter, index) => {
      let value: unknown
      if (Array.isArray(source)) value = source.find((entry) => isRecord(entry) && asLetter(pick(entry, ['letra', 'letter', 'alternativa'])) === letter) ?? source[index]
      else if (isRecord(source)) value = source[letter] ?? source[letter.toLowerCase()]
      else value = pick(item, [`alternativa${letter}`, `opcao${letter}`, `alternativa_${letter.toLowerCase()}`, `opcao_${letter.toLowerCase()}`])
      const label = optionText(value)
      return label ? [{ letter, text: label }] : []
    })
    const points = typeof item.pontos === 'number' ? item.pontos : undefined
    return prompt && options.length ? [{ id: item.id, prompt, options, points }] : []
  })
  return { questions, received: list.length }
}

/** Lê a resposta do POST /respostas, tolerando variações de nome dos campos. */
export function normalizeAnswer(raw: unknown, questionId: number | string, chosen: Alternativa): TrackAnswer {
  const body = isRecord(raw) ? raw : {}
  const flag = pick(body, ['acertou', 'correta', 'acerto', 'correct'])
  const correctLetter = asLetter(pick(body, ['alternativaCorreta', 'respostaCorreta', 'gabarito'])) ?? (typeof flag === 'string' ? asLetter(flag) : undefined)
  const correct = typeof flag === 'boolean' ? flag : correctLetter ? correctLetter === chosen : undefined
  const number = (value: unknown) => typeof value === 'number' && Number.isFinite(value) ? value : undefined
  // pontosDaQuestao é o valor da questão: o aluno só ganha esses pontos se acertou.
  const worth = number(body.pontosDaQuestao)
  const awarded = number(pick(body, ['pontos', 'pontuacao', 'points']))
  const points = awarded ?? (worth !== undefined && correct !== undefined ? (correct ? worth : 0) : undefined)
  return { questionId: String(questionId), chosen, correct, correctLetter, points }
}

/** Fecha a trilha: acertos e pontos ficam nulos quando o servidor não os informa. */
export function summarize(trackId: number, trackName: string, total: number, answers: TrackAnswer[], gainedPoints: number | null): TrackResult {
  const graded = answers.length > 0 && answers.every((answer) => answer.correct !== undefined)
  const reported = answers.length > 0 && answers.every((answer) => answer.points !== undefined)
  return {
    trackId, trackName, total, answers, finishedAt: new Date().toISOString(),
    correct: graded ? answers.filter((answer) => answer.correct).length : null,
    points: reported ? answers.reduce((sum, answer) => sum + (answer.points ?? 0), 0) : gainedPoints,
  }
}

const key = (kind: 'progress' | 'results', studentId: number) => `enigma:student:tracks:${kind}:${studentId}`
function read<T>(name: string, fallback: T): T {
  try { const stored = localStorage.getItem(name); return stored ? JSON.parse(stored) as T : fallback } catch { return fallback }
}
function write(name: string, value: unknown) {
  try { localStorage.setItem(name, JSON.stringify(value)) } catch { /* Sem armazenamento, o histórico vale só nesta aba. */ }
}

export function loadProgress(studentId: number, trackId: number, basePoints: number): TrackProgress {
  return read<Record<string, TrackProgress>>(key('progress', studentId), {})[String(trackId)] ?? { basePoints, answers: [] }
}
export function saveProgress(studentId: number, trackId: number, progress: TrackProgress) {
  write(key('progress', studentId), { ...read<Record<string, TrackProgress>>(key('progress', studentId), {}), [String(trackId)]: progress })
}
export function loadResults(studentId: number): TrackResult[] {
  return Object.values(read<Record<string, TrackResult>>(key('results', studentId), {})).sort((a, b) => b.finishedAt.localeCompare(a.finishedAt))
}
export function saveResult(studentId: number, result: TrackResult) {
  write(key('results', studentId), { ...read<Record<string, TrackResult>>(key('results', studentId), {}), [String(result.trackId)]: result })
}
