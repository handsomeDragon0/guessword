import { useEffect, useRef, useState } from 'react'
import {
  Chart as ChartJS,
  RadialLinearScale,
  PointElement,
  LineElement,
  Filler,
  Tooltip,
} from 'chart.js'
import { Radar } from 'react-chartjs-2'

ChartJS.register(RadialLinearScale, PointElement, LineElement, Filler, Tooltip)

export default function RadarChart({ targetScores }) {
  const chartRef = useRef(null)
  const [colors, setColors] = useState({
    text: '#a8a8a8',
    textMuted: '#787878',
    border: '#404040',
    radarTarget: 'rgba(200, 160, 96, 0.35)',
    radarTargetBorder: 'rgba(200, 160, 96, 0.9)',
  })

  useEffect(() => {
    const updateColors = () => {
      const style = getComputedStyle(document.documentElement)
      setColors({
        text: style.getPropertyValue('--text-secondary').trim() || '#a8a8a8',
        textMuted: style.getPropertyValue('--text-muted').trim() || '#787878',
        border: style.getPropertyValue('--border').trim() || '#404040',
        radarTarget: style.getPropertyValue('--radar-target').trim() || 'rgba(200, 160, 96, 0.35)',
        radarTargetBorder: style.getPropertyValue('--radar-target-border').trim() || 'rgba(200, 160, 96, 0.9)',
      })
    }
    updateColors()

    const observer = new MutationObserver(updateColors)
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] })
    return () => observer.disconnect()
  }, [])

  const dimensions = ['食物', '学习', '游戏', '科技', '艺术', '自然', '情感', '运动', '动物', '生活']

  const data = {
    labels: dimensions,
    datasets: [
      {
        label: '目标',
        data: targetScores || [],
        backgroundColor: colors.radarTarget,
        borderColor: colors.radarTargetBorder,
        borderWidth: 2,
        pointRadius: 0,
      },
    ],
  }

  const options = {
    responsive: true,
    maintainAspectRatio: true,
    animation: false,
    scales: {
      r: {
        beginAtZero: true,
        max: 1,
        ticks: {
          stepSize: 0.25,
          color: colors.textMuted,
          backdropColor: 'transparent',
          font: { size: 12 },
        },
        grid: {
          color: colors.border,
          lineWidth: 1,
        },
        angleLines: {
          color: colors.border,
          lineWidth: 1,
        },
        pointLabels: {
          color: colors.text,
          font: { size: 14 },
        },
      },
    },
    plugins: {
      legend: { display: false },
      tooltip: { enabled: false },
    },
  }

  return (
    <div className="radar-container">
      <Radar ref={chartRef} data={data} options={options} />
    </div>
  )
}
