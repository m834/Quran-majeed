import SwiftUI

/// One Rub el Hizb star: two squares at 45 degrees, with an optional ring at the centre.
func rubElHizb(_ center: CGPoint, side: CGFloat, ring: Bool = true) -> Path {
    var path = Path()
    let rect = CGRect(x: center.x - side / 2, y: center.y - side / 2, width: side, height: side)
    path.addRect(rect)
    let rotate = CGAffineTransform(translationX: center.x, y: center.y)
        .rotated(by: .pi / 4)
        .translatedBy(x: -center.x, y: -center.y)
    path.addPath(Path(rect), transform: rotate)
    if ring {
        let r = side * 0.19
        path.addEllipse(in: CGRect(x: center.x - r, y: center.y - r, width: r * 2, height: r * 2))
    }
    return path
}

/// The faint star lattice drawn behind screen headers. It fades out downwards.
struct StarPattern: View {
    var color: Color = Palette.gold
    var opacity: Double = 0.16
    var cell: CGFloat = 56

    var body: some View {
        Canvas { ctx, size in
            var y: CGFloat = 0
            while y < size.height + cell {
                var x: CGFloat = 0
                while x < size.width + cell {
                    let c = CGPoint(x: x + cell / 2, y: y + cell / 2)
                    var p = rubElHizb(c, side: cell * 0.43)
                    p.move(to: CGPoint(x: x, y: c.y)); p.addLine(to: CGPoint(x: x + cell * 0.17, y: c.y))
                    p.move(to: CGPoint(x: x + cell * 0.83, y: c.y)); p.addLine(to: CGPoint(x: x + cell, y: c.y))
                    p.move(to: CGPoint(x: c.x, y: y)); p.addLine(to: CGPoint(x: c.x, y: y + cell * 0.17))
                    p.move(to: CGPoint(x: c.x, y: y + cell * 0.83)); p.addLine(to: CGPoint(x: c.x, y: y + cell))
                    ctx.stroke(p, with: .color(color.opacity(opacity)), lineWidth: 1)
                    x += cell
                }
                y += cell
            }
        }
        .mask(LinearGradient(colors: [.black, .clear], startPoint: .top, endPoint: .bottom))
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// The large star and arch motifs on the emerald cards.
struct CardOrnament: View {
    var body: some View {
        Canvas { ctx, size in
            let gold = Palette.goldLight
            let c = CGPoint(x: size.width - 40, y: 40)
            ctx.stroke(rubElHizb(c, side: 120, ring: false), with: .color(gold.opacity(0.5)), lineWidth: 1.2)
            ctx.stroke(rubElHizb(c, side: 72, ring: false), with: .color(gold.opacity(0.35)), lineWidth: 1.2)
            ctx.stroke(Path(ellipseIn: CGRect(x: c.x - 22, y: c.y - 22, width: 44, height: 44)), with: .color(gold.opacity(0.5)), lineWidth: 1.2)
            ctx.stroke(Path(ellipseIn: CGRect(x: c.x - 100, y: c.y - 100, width: 200, height: 200)), with: .color(gold.opacity(0.25)), lineWidth: 1.2)
            var x: CGFloat = 0
            let base = size.height, top = size.height - 36, r: CGFloat = 12
            var arches = Path()
            while x < size.width {
                arches.move(to: CGPoint(x: x + 2, y: base))
                arches.addLine(to: CGPoint(x: x + 2, y: top))
                arches.addArc(center: CGPoint(x: x + 2 + r, y: top), radius: r, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
                arches.addLine(to: CGPoint(x: x + 2 + 2 * r, y: base))
                x += 28
            }
            ctx.stroke(arches, with: .color(gold.opacity(0.18)), lineWidth: 1)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// Surah number inside a gold diamond, as in the index lists.
struct SurahNumber: View {
    let n: Int
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 4).stroke(Palette.gold, lineWidth: 1.5)
                .frame(width: 26, height: 26).rotationEffect(.degrees(45))
            Text("\(n)").font(.system(size: 13, weight: .semibold)).foregroundStyle(Palette.ink)
        }
        .frame(width: 36, height: 36)
    }
}
