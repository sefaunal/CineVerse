import { crc32, deflateSync } from 'node:zlib'

type Rgb = [number, number, number]

/** A small PNG in poster proportions: one color, or two colors above each other. */
export function png(top: Rgb, bottom: Rgb = top, width = 80, height = 120): Buffer {
  const row = (color: Rgb) => Buffer.from([0, ...Array.from({ length: width }, () => color).flat()])
  const pixels = Buffer.concat(Array.from({ length: height }, (_, y) => row(y < height / 2 ? top : bottom)))
  const header = Buffer.alloc(13)
  header.writeUInt32BE(width, 0)
  header.writeUInt32BE(height, 4)
  header.set([8, 2, 0, 0, 0], 8)
  const chunk = (type: string, data: Buffer) => {
    const body = Buffer.concat([Buffer.from(type), data])
    const size = Buffer.alloc(4)
    size.writeUInt32BE(data.length)
    const checksum = Buffer.alloc(4)
    checksum.writeUInt32BE(crc32(body))
    return Buffer.concat([size, body, checksum])
  }
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', header), chunk('IDAT', deflateSync(pixels)), chunk('IEND', Buffer.alloc(0)),
  ])
}

export const RED: Rgb = [190, 30, 35]
export const BLUE: Rgb = [25, 60, 170]
export const GREEN: Rgb = [20, 120, 60]
export const CREAM: Rgb = [250, 235, 205]
