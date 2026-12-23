#if canImport(SwiftUI)
import SwiftUI

/// Expressive circular wavy progress ring matching Updora's Android Jetpack Compose indicator.
public struct WavyProgressRing: View {
    public let progress: Double?
    public let accentColor: Color
    public let trackColor: Color
    public let strokeWidth: CGFloat
    public let wavelength: CGFloat

    public init(
        progress: Double?,
        accentColor: Color,
        trackColor: Color,
        strokeWidth: CGFloat = 10,
        wavelength: CGFloat = 30
    ) {
        self.progress = progress
        self.accentColor = accentColor
        self.trackColor = trackColor
        self.strokeWidth = strokeWidth
        self.wavelength = wavelength
    }

    public var body: some View {
        TimelineView(.animation) { timeline in
            let time = timeline.date.timeIntervalSinceReferenceDate
            let phase = time * 3.2
            let spin = (progress == nil) ? (time * 1.8).truncatingRemainder(dividingBy: .pi * 2) : 0

            Canvas { ctx, size in
                let center = CGPoint(x: size.width / 2, y: size.height / 2)
                let baseRadius = min(size.width, size.height) / 2 - strokeWidth
                guard baseRadius > 4 else { return }

                let circumference = 2 * .pi * baseRadius
                let waveCount = max(8, Int((circumference / max(12, wavelength)).rounded()))
                let amplitude = min(3.4, strokeWidth * 0.34)

                var trackPath = Path()
                trackPath.addEllipse(in: CGRect(
                    x: center.x - baseRadius,
                    y: center.y - baseRadius,
                    width: baseRadius * 2,
                    height: baseRadius * 2
                ))
                ctx.stroke(trackPath, with: .color(trackColor), style: StrokeStyle(lineWidth: strokeWidth, lineCap: .round))

                let fraction = progress.map { min(max($0, 0), 1) } ?? 0.35
                guard fraction > 0.002 else { return }

                let startAngle = -Double.pi / 2 + spin
                let endAngle = startAngle + (2 * Double.pi * fraction)
                let steps = max(40, Int(240 * fraction))
                var activePath = Path()
                for i in 0...steps {
                    let t = Double(i) / Double(steps)
                    let angle = startAngle + (endAngle - startAngle) * t
                    let fade = progress == nil ? 1.0 : sin(t * Double.pi)
                    let r = baseRadius + sin(angle * Double(waveCount) + phase) * amplitude * min(1.0, fade * 3.0)
                    let pt = CGPoint(x: center.x + cos(angle) * r, y: center.y + sin(angle) * r)
                    if i == 0 { activePath.move(to: pt) } else { activePath.addLine(to: pt) }
                }
                ctx.stroke(activePath, with: .color(accentColor), style: StrokeStyle(lineWidth: strokeWidth, lineCap: .round, lineJoin: .round))
            }
        }
    }
}

public func formatBytes(_ bytes: Int64) -> String {
    guard bytes > 0 else { return "0 B" }
    let kb = 1024.0
    let mb = kb * 1024.0
    let gb = mb * 1024.0
    let val = Double(bytes)
    if val >= gb { return String(format: "%.2f GB", val / gb) }
    if val >= mb { return String(format: "%.1f MB", val / mb) }
    if val >= kb { return String(format: "%.0f KB", val / kb) }
    return "\(bytes) B"
}
#endif
