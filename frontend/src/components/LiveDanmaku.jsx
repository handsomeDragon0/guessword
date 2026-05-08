import { useEffect, useRef } from 'react'
import { useGameStore } from '../store/gameStore'

export default function LiveDanmaku() {
  const currentSubmissions = useGameStore((state) => state.currentSubmissions)

  // 自动滚动到底部
  const containerRef = useRef(null)
  useEffect(() => {
    if (containerRef.current) {
      containerRef.current.scrollTop = containerRef.current.scrollHeight
    }
  }, [currentSubmissions])

  return (
    <div className="card live-danmaku-card">
      <h3>
        实时弹幕
        <span className="badge">待选词</span>
      </h3>
      <div className="live-danmaku" ref={containerRef}>
        {currentSubmissions.length > 0 ? (
          currentSubmissions.map((sub, index) => (
            <div key={`${sub.word}-${index}`} className="danmaku-queue-item">
              <span className="danmaku-player">{sub.players && sub.players[0] ? sub.players[0] : '匿名'}</span>
              <span className="danmaku-word">
                {sub.word}
                {sub.duplicate && sub.wordCount > 1 && (
                  <span className="danmaku-duplicate-tag">第{sub.wordCount}次</span>
                )}
                {sub.score != null && (
                  <span className={`danmaku-score ${sub.correct ? 'danmaku-score-correct' : ''}`}>
                    {sub.correct ? '猜中!' : sub.inVocab ? `${(sub.score * 100).toFixed(1)}%` : '不在词库'}
                  </span>
                )}
              </span>
            </div>
          ))
        ) : (
          <div className="live-danmaku-empty">
            等待弹幕输入...
          </div>
        )}
      </div>
    </div>
  )
}
