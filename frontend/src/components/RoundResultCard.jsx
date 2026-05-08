import { useGameStore } from '../store/gameStore'

export default function RoundResultCard() {
  const lastRoundResult = useGameStore((state) => state.lastRoundResult)
  const roundNumber = useGameStore((state) => state.roundNumber)
  const targetLength = useGameStore((state) => state.targetLength)

  const getScoreColor = (s) => {
    if (s >= 0.6) return 'var(--success)'
    if (s >= 0.4) return '#8bc34a'
    if (s >= 0.2) return 'var(--warning)'
    return 'var(--primary)'
  }

  return (
    <div className={`card result-card ${lastRoundResult?.correct ? 'result-correct' : ''}`}>
      <h3>
        选举结果
        <span className="badge">第{roundNumber}轮</span>
      </h3>

      {/* 轮次结果 */}
      {lastRoundResult ? (
        <div className="result-layout">
          {/* 左侧：选举词 + 概率 */}
          <div className="result-left">
            <div className="result-word">{lastRoundResult.selectedWord}</div>
            <div className="result-score" style={{ color: lastRoundResult.correct ? 'var(--success)' : getScoreColor(lastRoundResult.score) }}>
              {lastRoundResult.correct ? '猜中!' : lastRoundResult.inVocab ? `${(lastRoundResult.score * 100).toFixed(1)}%` : '不在词库'}
            </div>
          </div>
          {/* 右侧：提名者 */}
          <div className="result-right">
            {lastRoundResult.contributors && lastRoundResult.contributors.length > 0 ? (
              <div className="result-contributors">
                {lastRoundResult.contributors.map((name, i) => (
                  <span key={i} className="contributor-tag">{name}</span>
                ))}
              </div>
            ) : (
              <span className="result-empty-inline">无提名者</span>
            )}
          </div>
        </div>
      ) : (
        <div className="result-empty">等待第一轮结束...</div>
      )}
    </div>
  )
}
