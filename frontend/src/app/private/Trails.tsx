import { useState } from 'react'
import { Status } from '@atoms'
import { PageHeading } from '@molecules'

// DADOS DE DEMONSTRAÇÃO: troque por chamadas à API (/relatorios/trilha/{id}) quando o AVA estiver ligado.
const POINTS = 10

const students = [
  { id: 1, name: 'Aluno 1' },
  { id: 2, name: 'Aluno 2' },
  { id: 3, name: 'Aluno 3' },
  { id: 4, name: 'Aluno 4' },
]

type Choice = 'A' | 'B' | 'C'

interface Track {
  id: number
  name: string
  questions: { text: string; correct: Choice }[]
  // Uma letra por questão, na ordem. Texto menor que o número de questões = aluno ainda não terminou.
  answers: Record<number, string>
}

export const tracks: Track[] = [
  {
    id: 1,
    name: 'Lógica de programação',
    questions: [
      { text: 'Qual estrutura repete um bloco enquanto a condição for verdadeira?', correct: 'B' },
      { text: 'O que é um algoritmo?', correct: 'A' },
      { text: 'Qual destes é um valor booleano?', correct: 'C' },
    ],
    answers: { 1: 'BAC', 2: 'BAB', 3: 'BCC', 4: 'BA' },
  },
  {
    id: 2,
    name: 'Conceitos de português',
    questions: [
      { text: 'Qual palavra é um substantivo?', correct: 'B' },
      { text: 'Qual frase está no plural?', correct: 'B' },
      { text: 'Qual é o antônimo de “claro”?', correct: 'A' },
    ],
    answers: { 1: 'BBA', 2: 'BAA', 3: 'CBA' },
  },
]
export function reportRows(track: Track) {
  return students.map((student) => {
    const given = track.answers[student.id] ?? ''
    const hits = [...given].filter((letter, index) => letter === track.questions[index]?.correct).length
    return { aluno: student.name, respondidas: given.length, acertos: hits, erros: given.length - hits, pontos: hits * POINTS }
  })
}

export function Trails() {
  const [trackId, setTrackId] = useState(tracks[0].id)
  const track = tracks.find((item) => item.id === trackId) ?? tracks[0]
  const total = track.questions.length

  const rows = students.map((student) => {
    const given = track.answers[student.id] ?? ''
    const hits = [...given].filter((letter, index) => letter === track.questions[index]?.correct).length
    return { ...student, answered: given.length, hits, wrong: given.length - hits, points: hits * POINTS }
  })

  const perQuestion = track.questions.map((question, index) => {
    const answered = students.filter((student) => (track.answers[student.id] ?? '').length > index)
    const hits = answered.filter((student) => track.answers[student.id][index] === question.correct).length
    return { ...question, answered: answered.length, rate: answered.length ? Math.round((hits / answered.length) * 100) : 0 }
    function reportRows(track: Track) {
    return students.map((student) => {
    const given = track.answers[student.id] ?? ''
    const hits = [...given].filter((letter, index) => letter === track.questions[index]?.correct).length
    return { aluno: student.name, respondidas: given.length, acertos: hits, erros: given.length - hits, pontos: hits * POINTS }
    })
}


})

  const totalAnswered = rows.reduce((sum, row) => sum + row.answered, 0)
  const totalHits = rows.reduce((sum, row) => sum + row.hits, 0)
  const classRate = totalAnswered ? Math.round((totalHits / totalAnswered) * 100) : 0

  return <>
    <PageHeading eyebrow="Área de trabalho / Aprendizagem" title="Trilhas" description="Acompanhe as questões e o desempenho dos alunos em cada trilha." />
    
    <section className="portal-panel">
      <label className="field"><span>Trilha</span>
        <select value={trackId} onChange={(event) => setTrackId(Number(event.target.value))}>
          {tracks.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
        </select>
      </label>
      <p className="subtle">{total} questões · acerto médio da turma: {classRate}%</p>
    </section>

    <section className="portal-panel">
      <div className="panel-heading"><h2>Desempenho dos alunos <Status>{rows.length}</Status></h2></div>
      <div className="table-wrap"><table>
        <thead><tr><th>Aluno</th><th>Respondidas</th><th>Acertos</th><th>Erros</th><th>Pontos</th><th>Situação</th></tr></thead>
        <tbody>{rows.map((row) => <tr key={row.id}>
          <td>{row.name}</td>
          <td>{row.answered}/{total}</td>
          <td>{row.hits}</td>
          <td>{row.wrong}</td>
          <td>{row.points}</td>
          <td>{row.answered === 0
            ? <Status tone="neutral">Não iniciou</Status>
            : row.answered < total
              ? <Status tone="amber">Em andamento</Status>
              : <Status tone="green">Concluiu</Status>}</td>
        </tr>)}</tbody>
      </table></div>
    </section>

    <section className="portal-panel">
      <div className="panel-heading"><h2>Questões da trilha</h2></div>
      <div className="table-wrap"><table>
        <thead><tr><th>Questão</th><th>Gabarito</th><th>Respostas</th><th>Taxa de acerto</th></tr></thead>
        <tbody>{perQuestion.map((question) => <tr key={question.text}>
          <td>{question.text}</td>
          <td>{question.correct}</td>
          <td>{question.answered}</td>
          <td><Status tone={question.rate >= 70 ? 'green' : question.rate >= 40 ? 'amber' : 'red'}>{question.rate}%</Status></td>
        </tr>)}</tbody>
      </table></div>
    </section>
  </>
}