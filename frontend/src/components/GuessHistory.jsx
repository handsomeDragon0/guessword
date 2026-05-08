import { useGameStore } from '../store/gameStore'
import { useEffect, useRef, useState } from 'react'
import {
  Chart as ChartJS,
  RadialLinearScale,
  PointElement,
  LineElement,
  Filler,
} from 'chart.js'
import { Radar } from 'react-chartjs-2'

ChartJS.register(RadialLinearScale, PointElement, LineElement, Filler)

export default function GuessHistory({ targetScores }) {
  const guessHistory = useGameStore((state) => state.guessHistory)
  const pinyinHint = useGameStore((state) => state.pinyinHint)
  const [lastHint, setLastHint] = useState('')
  const [latestGuessNumber, setLatestGuessNumber] = useState(null)

  const [colors, setColors] = useState({
    textMuted: '#ff0000',
    border: '#00ffff',
    radarTarget: 'rgba(255, 0, 255, 0.4)',
    radarTargetBorder: 'rgba(255, 255, 0, 1)',
  })

  useEffect(() => {
    const updateColors = () => {
      const style = getComputedStyle(document.documentElement)
      setColors({
        textMuted: style.getPropertyValue('--text-muted').trim() || '#ff0000',
        border: style.getPropertyValue('--border').trim() || '#00ffff',
        radarTarget: style.getPropertyValue('--radar-target').trim() || 'rgba(255, 0, 255, 0.4)',
        radarTargetBorder: style.getPropertyValue('--radar-target-border').trim() || 'rgba(255, 255, 0, 1)',
      })
    }
    updateColors()

    const observer = new MutationObserver(updateColors)
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] })
    return () => observer.disconnect()
  }, [])

  const getScoreColor = (score) => {
    if (score >= 0.6) return 'var(--success)'
    if (score >= 0.4) return '#8bc34a'
    if (score >= 0.2) return 'var(--warning)'
    if (score >= 0.1) return '#e91e63'
    return 'var(--primary)'
  }

  const uniqueHistory = () => {
    const wordMap = new Map()
    guessHistory.forEach(guess => {
      if (!wordMap.has(guess.word)) {
        wordMap.set(guess.word, guess)
      }
    })
    return Array.from(wordMap.values()).sort((a, b) => {
      if (a.correct) return -1
      if (b.correct) return 1
      // 不在词库的排最后
      if (!a.inVocab && b.inVocab) return 1
      if (a.inVocab && !b.inVocab) return -1
      return parseFloat(b.score) - parseFloat(a.score)
    })
  }

  const sortedHistory = guessHistory ? uniqueHistory() : []

  // 接近提示：最新猜测触发
  useEffect(() => {
    if (guessHistory.length === 0) return
    const latest = guessHistory[guessHistory.length - 1]
    if (latest && latest.guessNumber !== latestGuessNumber) {
      setLatestGuessNumber(latest.guessNumber)
      const hint = getScoreHint(latest.score, latest.correct)
      if (hint) {
        setLastHint(hint)
        const timer = setTimeout(() => setLastHint(''), 3000)
        return () => clearTimeout(timer)
      }
    }
  }, [guessHistory])

  const dimensions = ['食物', '学习', '游戏', '科技', '艺术', '自然', '情感', '运动', '动物', '生活']

  const radarData = {
    labels: dimensions,
    datasets: [
      {
        data: (targetScores || []).map(score => score * 2),
        backgroundColor: colors.radarTarget,
        borderColor: colors.radarTargetBorder,
        borderWidth: 1,
        pointRadius: 0,
      },
    ],
  }

  const radarOptions = {
    responsive: true,
    maintainAspectRatio: true,
    animation: false,
    scales: {
      r: {
        beginAtZero: true,
        max: 1,
        ticks: { display: false },
        grid: {
          color: colors.border,
          lineWidth: 2,
        },
        angleLines: {
          color: colors.border,
          lineWidth: 2,
        },
        pointLabels: {
          color: colors.textMuted,
          font: { size: 16, weight: 'bold' },
        },
      },
    },
    plugins: {
      legend: { display: false },
      tooltip: { enabled: false },
    },
  }

  const getScoreHint = (score, correct) => {
    if (correct) return ''
    if (score >= 0.8) return '🔥 就差一点！'
    if (score >= 0.6) return '🔥 接近了！'
    return ''
  }

  return (
    <div className="card guess-history-card">
      <h3>
        历史猜测
        <span className="badge">{guessHistory.length}/120次</span>
        <span className="card-hint">超过60、90轮会有拼音提示，超过120次自动进入下一回合</span>
        {pinyinHint && pinyinHint.active && (
          <span className="pinyin-hint-inline">
            <span className="pinyin-hint-label">拼音提示</span>
            <span className="pinyin-hint-pinyins">
              {pinyinHint.displayPinyins.map((pinyin, idx) => (
                <span key={idx} className={`pinyin-char ${pinyinHint.revealed[idx] ? 'pinyin-revealed' : ''}`}>
                  {pinyin}
                </span>
              ))}
            </span>
          </span>
        )}
      </h3>
      <div className="progress-bar-wrapper">
        <div className="progress-bar" style={{ width: `${(guessHistory.length / 120) * 100}%` }} />
      </div>
      {lastHint && (
        <div className="proximity-hint">{lastHint}</div>
      )}
      <div className="guess-history-wrapper">
        {/* 雷达图作为背景水印 */}
        <div className="radar-watermark">
          <Radar data={radarData} options={radarOptions} />
          <div className="radar-center-text">目标画像</div>
        </div>
        {/* 历史猜测列表 */}
        <div className="guess-history">
          {sortedHistory.length > 0 ? (
            sortedHistory.map((guess, index) => (
              <div key={`${guess.guessNumber}-${guess.word}`} className={`history-item ${guess.correct ? 'correct' : ''} ${guess.guessNumber === latestGuessNumber ? 'history-item-new' : ''}`}>
                <span className="history-round">#{guess.guessNumber}</span>
                <span className="history-word">{guess.word}</span>
                <span className="history-score" style={{ color: guess.correct ? 'var(--success)' : getScoreColor(guess.score) }}>
                  {guess.correct ? '猜中!' : guess.inVocab ? `${(guess.score * 100).toFixed(1)}%` : '不在词库'}
                </span>
              </div>
            ))
          ) : (
            <div className="live-danmaku-empty">
              等待猜测...
            </div>
          )}
        </div>
      </div>
    </div>
  )
}
