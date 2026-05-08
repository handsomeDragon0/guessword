import { useGameStore } from '../store/gameStore'

export default function Leaderboard() {
  const leaderboard = useGameStore((state) => state.leaderboard)
  const previousAnswer = useGameStore((state) => state.previousAnswer)
  const previousWinner = useGameStore((state) => state.previousWinner)

  return (
    <>
      {/* 上一局结果 */}
      <div className="card last-game-card">
        <h3>上一局结果</h3>
        {previousAnswer ? (
          <div className="last-game-info">
            <div className="last-game-row">
              <span className="last-game-label">胜出者</span>
              <span className="last-game-winner">{previousWinner || '无人猜中'}</span>
            </div>
            <div className="last-game-row">
              <span className="last-game-label">最终答案</span>
              <span className="last-game-answer">{previousAnswer}</span>
            </div>
          </div>
        ) : (
          <div className="last-game-empty">暂无上一局记录</div>
        )}
      </div>

      {/* 排行榜 */}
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
                  {index + 1}
                </span>
                <span className="player-name">{player.nickname}</span>
                <span className="player-wins">{player.totalWins}胜</span>
              </div>
            ))
          ) : (
            <div className="live-danmaku-empty">
              暂无数据
            </div>
          )}
        </div>
      </div>
    </>
  )
}
