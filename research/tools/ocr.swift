import Foundation
import Vision
import AppKit

// usage: ocr <image> [--lines]
let args = CommandLine.arguments
guard args.count >= 2 else { print("usage: ocr <image>"); exit(1) }
let path = args[1]
guard let img = NSImage(contentsOfFile: path),
      let cg = img.cgImage(forProposedRect: nil, context: nil, hints: nil) else {
    print("ERR: cannot load image"); exit(2)
}
let req = VNRecognizeTextRequest()
req.recognitionLevel = .accurate
req.recognitionLanguages = ["zh-Hans", "en-US"]
req.usesLanguageCorrection = true
let handler = VNImageRequestHandler(cgImage: cg, options: [:])
do { try handler.perform([req]) } catch { print("ERR: \(error)"); exit(3) }
guard let obs = req.results else { print(""); exit(0) }
struct Line { let text: String; let x: CGFloat; let y: CGFloat; let h: CGFloat }
var lines: [Line] = []
for o in obs {
    guard let c = o.topCandidates(1).first else { continue }
    let bb = o.boundingBox
    lines.append(Line(text: c.string, x: bb.minX, y: bb.minY, h: bb.height))
}
// sort top-to-bottom (Vision y is bottom-up), then left-to-right
lines.sort { a, b in
    if abs(a.y - b.y) > 0.012 { return a.y > b.y }
    return a.x < b.x
}
var out: [String] = []
var lastY: CGFloat = -1
var buf: [String] = []
for l in lines {
    if lastY < 0 || abs(l.y - lastY) <= 0.012 {
        buf.append(l.text)
    } else {
        out.append(buf.joined(separator: " | "))
        buf = [l.text]
    }
    lastY = l.y
}
if !buf.isEmpty { out.append(buf.joined(separator: " | ")) }
print(out.joined(separator: "\n"))
