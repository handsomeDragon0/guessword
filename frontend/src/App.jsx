import { useEffect, useState, useCallback, useRef } from 'react'
import { useGameStore } from './store/gameStore'
import { useWebSocket } from './hooks/useWebSocket'
import LiveDanmaku from './components/LiveDanmaku'
import GuessHistory from './components/GuessHistory'
import ThemeSwitcher from './components/ThemeSwitcher'
import Leaderboard from './components/Leaderboard'

function App() {
  // 初始化 WebSocket 连接
  useWebSocket()

  const [targetScores, setTargetScores] = useState([])

  const updateGameState = useGameStore((state) => state.updateGameState)
  const setLeaderboard = useGameStore((state) => state.setLeaderboard)
  const isActive = useGameStore((state) => state.isActive)
  const targetWord = useGameStore((state) => state.targetWord)
  const winner = useGameStore((state) => state.winner)
  const gameId = useGameStore((state) => state.gameId)

  // 加载游戏状态
  const loadGameState = useCallback(async () => {
    try {
      const res = await fetch('/api/room/status')
      const data = await res.json()
      updateGameState(data)
      return data
    } catch (e) {
      return null
    }
  }, [updateGameState])

  // 加载排行榜
  const loadLeaderboard = useCallback(async () => {
    try {
      const res = await fetch('/api/leaderboard?limit=10')
      const data = await res.json()
      setLeaderboard(data)
    } catch (e) {}
  }, [setLeaderboard])

  // 初始化雷达图（只获取目标词维度）
  const initRadarChart = useCallback(async () => {
    try {
      const res = await fetch('/api/dimensions', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ word: '' }),
      })
      const data = await res.json()
      setTargetScores(data.targetScores || [])
    } catch (e) {}
  }, [])

  // 初始化
  useEffect(() => {
    loadLeaderboard()
    loadGameState().then(() => {
      initRadarChart()
    })
  }, [loadGameState, loadLeaderboard, initRadarChart])

  // 监听新游戏开始
  const prevGameIdRef = useRef(null)
  useEffect(() => {
    if (gameId && prevGameIdRef.current && gameId !== prevGameIdRef.current && isActive) {
      loadGameState()
      loadLeaderboard()
      initRadarChart()
    }
    prevGameIdRef.current = gameId
  }, [gameId, isActive, loadGameState, loadLeaderboard, initRadarChart])

  return (
    <div className="container">
      {/* Header */}
      <div className="header">
        <div className="header-top">
          <h1>猜词游戏</h1>
          <span className="game-rules">弹幕发送两字词语参与猜测，系统实时计算与目标词的语义关联度，关联度最高的玩家获胜。每人每10秒最多提交3个词，超过250次无人猜中自动换题。</span>
          <ThemeSwitcher />
        </div>
        {!isActive && winner && (
          <div className="winner-banner">
            <h2>🎉 {winner} 猜中了！</h2>
            <p>答案：{targetWord}</p>
          </div>
        )}
      </div>

      {/* 顶部：左边（上一局结果 + 实时弹幕） + 右边（排行榜） */}
      <div className="top-row">
        <div className="top-left">
          <LastGameResult />
          <LiveDanmaku />
        </div>
        <LeaderboardCard />
      </div>

      {/* 下方单列布局 */}
      <div className="main-column">
        <GuessHistory targetScores={targetScores} />
      </div>
    </div>
  )
}

// 上一局结果组件
function LastGameResult() {
  const previousAnswer = useGameStore((state) => state.previousAnswer)
  const previousWinner = useGameStore((state) => state.previousWinner)

  return (
    <div className="card last-game-card">
      <h3>上一局结果</h3>
      {previousAnswer ? (
        <div className="last-game-row">
          <span className="last-game-winner">{previousWinner || '无人猜中'}</span>
          <span className="last-game-answer">{previousAnswer}</span>
        </div>
      ) : (
        <div className="last-game-empty">暂无上一局记录</div>
      )}
    </div>
  )
}

// 排行榜卡片组件（只返回卡片部分）
function LeaderboardCard() {
  const leaderboard = useGameStore((state) => state.leaderboard)

  return (
    <div className="card leaderboard-card">
      <h3>
        🏆 排行榜
        <span className="badge">{leaderboard?.length || 0}人</span>
      </h3>
      <div className="leaderboard">
        {leaderboard && leaderboard.length > 0 ? (
          leaderboard.map((player, index) => (
            <div
              key={player.id || index}
              className={`leaderboard-item ${index < 3 ? `top-${index + 1}` : ''}`}
            >
              <span className={`rank ${index < 3 ? `rank-${index + 1}` : ''}`}>
                {index === 0 ? '🥇' : index === 1 ? '🥈' : index === 2 ? '🥉' : index + 1}
              </span>
              <span className={`player-name ${index === 0 ? 'player-champion' : index === 1 ? 'player-runnerup' : ''}`}>
                {player.nickname}
              </span>
              <span className={`player-wins ${index === 0 ? 'wins-champion' : index === 1 ? 'wins-runnerup' : ''}`}>
                {player.totalWins}胜
              </span>
            </div>
          ))
        ) : (
          <div className="live-danmaku-empty">
            暂无数据
          </div>
        )}
      </div>
    </div>
  )
}

export default App
