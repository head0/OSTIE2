// Draws the placeholder app icon: "OS" in the ink colour on the panel colour (core Design.day), 1024 x 1024, no alpha
// (App Store Connect refuses an icon with one). Run from the repository root:
//   swift tools/icon/make-icon.swift
import AppKit

let size = 1024
let out = "ios/OSTIE/Assets.xcassets/AppIcon.appiconset/icon-1024.png"
let space = CGColorSpace(name: CGColorSpace.sRGB)!
let ctx = CGContext(data: nil, width: size, height: size, bitsPerComponent: 8, bytesPerRow: 0, space: space,
                    bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
ctx.setFillColor(CGColor(red: 0x14 / 255, green: 0x18 / 255, blue: 0x1B / 255, alpha: 1))
ctx.fill(CGRect(x: 0, y: 0, width: size, height: size))
NSGraphicsContext.current = NSGraphicsContext(cgContext: ctx, flipped: false)
let text = NSAttributedString(string: "OS", attributes: [
    .font: NSFont.systemFont(ofSize: 460, weight: .heavy),
    .foregroundColor: NSColor(red: 0xF4 / 255, green: 0xF1 / 255, blue: 0xE8 / 255, alpha: 1),
    .kern: 12,
])
let box = text.size()
text.draw(at: NSPoint(x: (CGFloat(size) - box.width) / 2, y: (CGFloat(size) - box.height) / 2))
let png = NSBitmapImageRep(cgImage: ctx.makeImage()!).representation(using: .png, properties: [:])!
try png.write(to: URL(fileURLWithPath: out))
