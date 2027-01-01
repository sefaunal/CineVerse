import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync, statSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'

const root = fileURLToPath(new URL('../../../', import.meta.url))

/** The only files that may contain Turkish: translations, and code or test data about Turkish text handling. */
const ALLOWED = [
  'backend/src/main/resources/messages_tr.properties',
  'backend/src/test/java/com/sefaunal/cineverse/ProblemLanguageTest.java',
  'backend/src/test/java/com/sefaunal/cineverse/TurkishTextTest.java',
  'docs/api.md',
  'frontend/i18n/locales/tr.json',
  'frontend/tests/e2e/language.spec.ts',
  'frontend/tests/unit/format.test.ts',
  'frontend/tests/unit/repositoryLanguage.test.ts',
]

/** A language is listed by its own name. */
const OWN_NAME = 'Türkçe'
const LETTERS = /[çğıöşüÇĞİÖŞÜ]/
/** Words without special letters that used to appear in names, routes and comments. */
const WORDS = /\b(?:filmler|oyuncular|yonetim|giris|kayit|hesap|turler|diller|uyeler|sirala|sayfa|parola|deneme|komedi|kullanici|yorum|ekle|kaydet)\b/i

const files = execFileSync('git', ['ls-files', '--cached', '--others', '--exclude-standard'], { cwd: root, encoding: 'utf8' })
  .split('\n')
  .filter(file => file && existsSync(root + file) && statSync(root + file).isFile())

function turkishLines(file: string): string[] {
  const content = readFileSync(root + file)
  if (content.includes(0)) {
    return []
  }
  return content.toString('utf8').replaceAll(OWN_NAME, '').split('\n').flatMap((line, index) =>
    LETTERS.test(line) || WORDS.test(line) ? [`${file}:${index + 1}: ${line.trim().slice(0, 120)}`] : [])
}

describe('the repository is in English', () => {
  it('looks at the whole repository', () => {
    expect(files).toEqual(expect.arrayContaining(['README.md', 'backend/pom.xml', 'frontend/package.json']))
  })

  it('has no Turkish file names', () => {
    expect(files.filter(file => LETTERS.test(file) || WORDS.test(file.replace(/[/.[\]_-]/g, ' ')))).toEqual([])
  })

  it('has no Turkish text outside the listed files', () => {
    expect(files.filter(file => !ALLOWED.includes(file)).flatMap(turkishLines).join('\n')).toBe('')
  })

  it('lists no file that does not need to be listed', () => {
    expect(ALLOWED.filter(file => !files.includes(file) || !turkishLines(file).length)).toEqual([])
  })
})
