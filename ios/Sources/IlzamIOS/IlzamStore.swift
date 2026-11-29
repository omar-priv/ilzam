import Foundation
import SwiftUI
import Combine
import UniformTypeIdentifiers

struct StudySession: Codable, Identifiable, Equatable {
    var id: String
    var dateKey: String
    var subject: String
    var lesson: String
    var plannedMinutes: Int
    var doneMinutes: Int
    var startedAt: Date
    var endsAt: Date
    var uptimeStart: TimeInterval
    var wallStart: Date
    var pausedTotal: TimeInterval
    var pausedAtUptime: TimeInterval?
    var finished: Bool
    var failed: Bool
    var exits: Int
    var strict: Bool
    var phoneAway: Bool
    var guardOff: Int
    var tampered: Bool
    var photoBefore: Data?
    var photoAfter: Data?
    var qDone: Int
    var qUnderstood: Int
    var qMoreTime: Int
    var reason: String
    var note: String
    var systemNote: String

    init(subject: String, lesson: String, plannedMinutes: Int, strict: Bool,
         photoBefore: Data? = nil, startedAt: Date = Date(),
         uptimeStart: TimeInterval = ProcessInfo.processInfo.systemUptime) {
        self.id = UUID().uuidString
        self.dateKey = Self.dayKey(startedAt)
        self.subject = subject
        self.lesson = lesson
        self.plannedMinutes = plannedMinutes
        self.doneMinutes = 0
        self.startedAt = startedAt
        self.endsAt = startedAt.addingTimeInterval(TimeInterval(plannedMinutes * 60))
        self.uptimeStart = uptimeStart
        self.wallStart = startedAt
        self.pausedTotal = 0
        self.pausedAtUptime = nil
        self.finished = false
        self.failed = false
        self.exits = 0
        self.strict = strict
        self.phoneAway = false
        self.guardOff = 0
        self.tampered = false
        self.photoBefore = photoBefore
        self.photoAfter = nil
        self.qDone = 0
        self.qUnderstood = 0
        self.qMoreTime = 0
        self.reason = ""
        self.note = ""
        self.systemNote = ""
    }

    static func dayKey(_ date: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.calendar = Calendar(identifier: .gregorian)
        f.timeZone = .current
        f.dateFormat = "yyyy-MM-dd"
        return f.string(from: date)
    }

    func remainingSeconds(now: Date = Date(),
                          uptime: TimeInterval = ProcessInfo.processInfo.systemUptime) -> TimeInterval {
        let duration = TimeInterval(max(0, plannedMinutes) * 60)
        guard uptimeStart > 0, uptime >= uptimeStart else {
            return max(0, endsAt.timeIntervalSince(now))
        }
        var elapsed = uptime - uptimeStart - pausedTotal
        if let pausedAtUptime {
            elapsed -= max(0, uptime - pausedAtUptime)
        }
        return max(0, duration - max(0, elapsed))
    }

    func elapsedSeconds(now: Date = Date(),
                        uptime: TimeInterval = ProcessInfo.processInfo.systemUptime) -> TimeInterval {
        max(0, TimeInterval(plannedMinutes * 60) - remainingSeconds(now: now, uptime: uptime))
    }

    var isClean: Bool {
        finished && !failed && exits == 0 && guardOff == 0 && !tampered
    }

    var sessionPoints: Int {
        if failed { return 0 }
        var value = max(0, doneMinutes)
        if isClean { value += 15 }
        if photoAfter != nil { value += 5 }
        value -= max(0, exits) * 5
        value -= max(0, guardOff) * 10
        if tampered { value -= 15 }
        return max(0, value)
    }
}

struct IlzamState: Codable {
    var sessions: [StudySession] = []
    var activeSession: StudySession?
    var debtMinutes = 0
    var breaks = 0
    var breakMinutes = 0
    var attempts = 0
    var subjects = ["رياضيات", "عربي", "إنجليزي", "تاريخ الأردن"]
    var dailyGoal = 60
    var reminderEnabled = false
    var reminderHour = 19
    var reminderMinute = 0
    var challengeStart: Date?
    var dream = ""
    var tone = 0
    var allowRoast = true
    var lastBackgroundAt: Date?
    var lastEscapeAt: Date?
    var lastViolation = ""
    var lastViolationAt: Date?
    var pendingReviewID: String?
}

struct ChallengeDay: Identifiable {
    let id: Int
    let date: Date
    let minutes: Int
    let status: Int // 0 missed, 1 met, 2 future, 3 today not yet met
}

@MainActor
final class IlzamStore: ObservableObject {
    @Published private(set) var data: IlzamState
    @Published var pendingReview: StudySession?

    private let storageURL: URL

    init(storageURL: URL? = nil) {
        if let storageURL {
            self.storageURL = storageURL
        } else {
            let root = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            let folder = root.appendingPathComponent("Ilzam", isDirectory: true)
            try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            self.storageURL = folder.appendingPathComponent("state.json")
        }
        self.data = IlzamState()
        restoreFromDisk()
    }

    var sessions: [StudySession] { data.sessions }
    var activeSession: StudySession? { data.activeSession }
    var debtMinutes: Int { data.debtMinutes }
    var subjects: [String] { data.subjects }
    var dailyGoal: Int { data.dailyGoal }
    var reminderEnabled: Bool { data.reminderEnabled }
    var reminderHour: Int { data.reminderHour }
    var reminderMinute: Int { data.reminderMinute }
    var attempts: Int { data.attempts }
    var dream: String { data.dream }
    var tone: Int { data.tone }

    var totalStudyMinutes: Int {
        data.sessions.filter { $0.finished && !$0.failed }.reduce(0) { $0 + $1.doneMinutes }
    }

    var minutesToday: Int {
        let key = StudySession.dayKey(Date())
        return data.sessions.filter { $0.dateKey == key && $0.finished && !$0.failed }
            .reduce(0) { $0 + $1.doneMinutes }
    }

    var successCount: Int { data.sessions.filter { $0.finished && !$0.failed }.count }
    var failCount: Int { data.sessions.filter(\.failed).count }
    var cleanCount: Int { data.sessions.filter(\.isClean).count }
    var totalExits: Int { data.sessions.reduce(0) { $0 + $1.exits } }
    var brokenStreakSessions: Int {
        data.sessions.filter { $0.finished && !$0.failed && $0.exits >= 3 }.count
    }

    var points: Int {
        let value = totalStudyMinutes - data.breaks * 15 - failCount * 5
            - brokenStreakSessions * 5 + streak * 10
        return max(0, value)
    }

    private let rankNames = ["مبتدئ", "ملتزم", "منضبط", "فولاذي", "أسطورة"]
    private let rankThresholds = [0, 100, 300, 600, 1000]

    var rankIndex: Int {
        rankThresholds.lastIndex(where: { points >= $0 }) ?? 0
    }
    var rank: String { rankNames[rankIndex] }
    var rankFloor: Int { rankThresholds[rankIndex] }
    var rankNext: Int { rankThresholds[min(rankIndex + 1, rankThresholds.count - 1)] }
    var rankProgress: Double {
        guard rankNext > rankFloor else { return 1 }
        return min(1, max(0, Double(points - rankFloor) / Double(rankNext - rankFloor)))
    }

    private var successfulDays: Set<String> {
        Set(data.sessions.filter {
            $0.finished && !$0.failed && $0.doneMinutes > 0 && $0.exits < 3
        }.map(\.dateKey))
    }

    var streak: Int {
        let days = successfulDays
        var cursor = Calendar.current.startOfDay(for: Date())
        if !days.contains(StudySession.dayKey(cursor)) {
            guard let yesterday = Calendar.current.date(byAdding: .day, value: -1, to: cursor),
                  days.contains(StudySession.dayKey(yesterday)) else { return 0 }
            cursor = yesterday
        }
        var count = 0
        while days.contains(StudySession.dayKey(cursor)) {
            count += 1
            guard let previous = Calendar.current.date(byAdding: .day, value: -1, to: cursor) else { break }
            cursor = previous
        }
        return count
    }

    var bestStreak: Int {
        let keys = successfulDays.sorted()
        var best = 0
        for key in keys {
            guard let date = Self.parseDay(key),
                  let previous = Calendar.current.date(byAdding: .day, value: -1, to: date),
                  !successfulDays.contains(StudySession.dayKey(previous)) else { continue }
            var run = 0
            var cursor = date
            while successfulDays.contains(StudySession.dayKey(cursor)) {
                run += 1
                guard let next = Calendar.current.date(byAdding: .day, value: 1, to: cursor) else { break }
                cursor = next
            }
            best = max(best, run)
        }
        return best
    }

    var sevenDayStats: [(label: String, minutes: Int)] {
        let today = Calendar.current.startOfDay(for: Date())
        return (0..<7).compactMap { offset in
            guard let day = Calendar.current.date(byAdding: .day, value: offset - 6, to: today) else { return nil }
            let key = StudySession.dayKey(day)
            let total = data.sessions.filter { $0.dateKey == key && $0.finished && !$0.failed }
                .reduce(0) { $0 + $1.doneMinutes }
            let label = DateFormatter.localizedString(from: day, dateStyle: .none, timeStyle: .none)
            let weekday = Calendar.current.shortWeekdaySymbols[Calendar.current.component(.weekday, from: day) - 1]
            return (label.isEmpty ? weekday : String(weekday.prefix(2)), total)
        }
    }

    var subjectTotals: [(subject: String, minutes: Int)] {
        Dictionary(grouping: data.sessions.filter { $0.finished && !$0.failed }, by: \.subject)
            .map { (subject: $0.key, minutes: $0.value.reduce(0) { $0 + $1.doneMinutes }) }
            .sorted { $0.minutes > $1.minutes }
    }

    var challengeDays: [ChallengeDay] {
        guard let start = data.challengeStart else { return [] }
        let base = Calendar.current.startOfDay(for: start)
        let today = Calendar.current.startOfDay(for: Date())
        let need = max(15, dailyGoal / 2)
        return (0..<7).compactMap { index in
            guard let date = Calendar.current.date(byAdding: .day, value: index, to: base) else { return nil }
            let key = StudySession.dayKey(date)
            let minutes = data.sessions.filter { $0.dateKey == key && $0.finished && !$0.failed }
                .reduce(0) { $0 + $1.doneMinutes }
            let status = date > today ? 2 : (minutes >= need ? 1 : (date == today ? 3 : 0))
            return ChallengeDay(id: index, date: date, minutes: minutes, status: status)
        }
    }

    var challengeDoneDays: Int { challengeDays.filter { $0.status == 1 }.count }
    var challengeIsActive: Bool {
        guard let start = data.challengeStart,
              let end = Calendar.current.date(byAdding: .day, value: 7, to: start) else { return false }
        return Date() < end
    }

    func startSession(subject: String, lesson: String, minutes: Int,
                      strict: Bool, photoBefore: Data? = nil) {
        guard data.activeSession == nil else { return }
        let requested = min(360, max(10, minutes))
        let debt = min(20, data.debtMinutes)
        data.debtMinutes -= debt
        let session = StudySession(subject: subject, lesson: lesson,
                                   plannedMinutes: requested + debt, strict: strict,
                                   photoBefore: photoBefore)
        data.activeSession = session
        persist()
    }

    func refreshSession(now: Date = Date(),
                        uptime: TimeInterval = ProcessInfo.processInfo.systemUptime) {
        guard var session = data.activeSession else { return }
        var changed = false
        if !session.tampered && session.uptimeStart > 0 && uptime >= session.uptimeStart {
            let expectedWall = session.wallStart.addingTimeInterval(uptime - session.uptimeStart)
            if abs(now.timeIntervalSince(expectedWall)) > 120 {
                session.tampered = true
                data.debtMinutes = min(60, data.debtMinutes + 10)
                registerViolation("تغيير ساعة الجهاز أثناء الجلسة")
                session.systemNote = "تغيّر وقت الجهاز أثناء الجلسة"
                changed = true
            }
        }
        if session.remainingSeconds(now: now, uptime: uptime) <= 0 {
            session.doneMinutes = session.plannedMinutes
            session.finished = true
            session.endsAt = now
            data.sessions.insert(session, at: 0)
            data.activeSession = nil
            data.pendingReviewID = session.id
            pendingReview = session
            changed = true
        } else if changed {
            data.activeSession = session
        }
        // The display timer ticks every second; do not rewrite the full JSON database each tick.
        if changed { persist() }
    }

    func endSessionEarly() -> Bool {
        guard var session = data.activeSession else { return false }
        data.attempts += 1
        let elapsed = session.elapsedSeconds()
        let total = TimeInterval(session.plannedMinutes * 60)
        if session.strict && elapsed < total / 2 {
            data.debtMinutes = min(60, data.debtMinutes + 3)
            registerViolation("محاولة استسلام قبل نص الوقت")
            persist()
            return false
        }
        let elapsedMinutes = max(0, Int(elapsed / 60))
        session.doneMinutes = elapsedMinutes
        session.finished = true
        session.failed = true
        session.endsAt = Date()
        session.systemNote = "أنهيت الجلسة قبل اكتمال الوقت"
        data.debtMinutes = min(60, data.debtMinutes + (session.strict ? 10 : 5))
        data.sessions.insert(session, at: 0)
        data.activeSession = nil
        data.pendingReviewID = session.id
        pendingReview = session
        persist()
        return true
    }

    func recordBackgroundExit() {
        guard var session = data.activeSession else { return }
        let now = Date()
        if let last = data.lastEscapeAt, now.timeIntervalSince(last) < 12 { return }
        session.exits += 1
        data.activeSession = session
        data.lastEscapeAt = now
        data.debtMinutes = min(60, data.debtMinutes + 5)
        registerViolation("مغادرة التطبيق أثناء الجلسة")
        persist()
    }

    func sceneDidEnterBackground() {
        guard data.activeSession != nil else { return }
        data.lastBackgroundAt = Date()
        persist()
    }

    func sceneDidBecomeActive() {
        if let last = data.lastBackgroundAt, Date().timeIntervalSince(last) >= 4 {
            recordBackgroundExit()
        }
        data.lastBackgroundAt = nil
        refreshSession()
        persist()
    }

    func pauseSession() {
        guard var session = data.activeSession, session.pausedAtUptime == nil else { return }
        let remaining = session.remainingSeconds()
        session.pausedAtUptime = ProcessInfo.processInfo.systemUptime
        session.endsAt = Date().addingTimeInterval(remaining)
        data.activeSession = session
        persist()
    }

    func resumeSession() {
        guard var session = data.activeSession, let pause = session.pausedAtUptime else { return }
        let nowUptime = ProcessInfo.processInfo.systemUptime
        session.pausedTotal += max(0, nowUptime - pause)
        session.pausedAtUptime = nil
        session.endsAt = Date().addingTimeInterval(session.remainingSeconds())
        data.activeSession = session
        persist()
    }

    func togglePhoneAway() {
        guard var session = data.activeSession else { return }
        session.phoneAway.toggle()
        data.activeSession = session
        persist()
    }

    func setAfterPhoto(_ image: Data?) {
        guard var session = data.activeSession else { return }
        session.photoAfter = image
        data.activeSession = session
        persist()
    }

    func saveReview(sessionID: String, qDone: Int, qUnderstood: Int,
                    qMoreTime: Int, reason: String, note: String) {
        guard let index = data.sessions.firstIndex(where: { $0.id == sessionID }) else {
            pendingReview = nil
            data.pendingReviewID = nil
            persist()
            return
        }
        data.sessions[index].qDone = qDone
        data.sessions[index].qUnderstood = qUnderstood
        data.sessions[index].qMoreTime = qMoreTime
        data.sessions[index].reason = reason
        data.sessions[index].note = note
        data.pendingReviewID = nil
        pendingReview = nil
        persist()
    }

    func skipReview() {
        data.pendingReviewID = nil
        pendingReview = nil
        persist()
    }

    func addSubject(_ name: String) {
        let clean = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty, !data.subjects.contains(where: { $0.localizedCaseInsensitiveCompare(clean) == .orderedSame }) else { return }
        data.subjects.append(clean)
        persist()
    }

    func removeSubject(_ name: String) {
        guard data.subjects.count > 1 else { return }
        data.subjects.removeAll { $0 == name }
        persist()
    }

    func setDailyGoal(_ value: Int) {
        data.dailyGoal = min(360, max(15, value))
        persist()
    }

    func setReminder(enabled: Bool, hour: Int, minute: Int) {
        data.reminderEnabled = enabled
        data.reminderHour = min(23, max(0, hour))
        data.reminderMinute = min(59, max(0, minute))
        persist()
    }

    func setDream(_ value: String) {
        data.dream = String(value.prefix(180))
        persist()
    }

    func setTone(_ value: Int) {
        data.tone = min(2, max(0, value))
        persist()
    }

    func startChallenge() {
        data.challengeStart = Calendar.current.startOfDay(for: Date())
        persist()
    }

    func clearChallenge() {
        data.challengeStart = nil
        persist()
    }

    func addBreak(minutes: Int) {
        data.breaks += 1
        data.breakMinutes += max(0, minutes)
        persist()
    }

    var motivationalMessage: String {
        let goal = data.dream.isEmpty ? "الهدف اللي كتبته لنفسك" : data.dream
        switch data.tone {
        case 1:
            return "لا تبيع وقتك على الفاضي. ارجع لكتابك وقرّب من: \(goal)"
        case 2:
            return "خطوة صغيرة بثبات أحسن من حماس يوم واحد. تذكّر: \(goal)"
        default:
            return "كل جلسة صادقة بتقرّبك من هدفك: \(goal)"
        }
    }

    func backupData() -> Data? {
        try? JSONEncoder.ilzam.encode(data)
    }

    func restoreBackup(_ bytes: Data) -> Bool {
        guard let restored = try? JSONDecoder.ilzam.decode(IlzamState.self, from: bytes),
              restored.sessions.count < 100_000,
              restored.subjects.count < 500 else { return false }
        data = restored
        if let id = restored.pendingReviewID {
            pendingReview = restored.sessions.first(where: { $0.id == id })
        } else {
            pendingReview = nil
        }
        persist()
        return true
    }

    func resetAll() {
        data = IlzamState()
        pendingReview = nil
        persist()
    }

    private func registerViolation(_ reason: String) {
        data.attempts += 1
        data.lastViolation = reason
        data.lastViolationAt = Date()
    }

    private func restoreFromDisk() {
        guard let bytes = try? Data(contentsOf: storageURL),
              let saved = try? JSONDecoder.ilzam.decode(IlzamState.self, from: bytes) else { return }
        data = saved
        if let id = saved.pendingReviewID {
            pendingReview = saved.sessions.first(where: { $0.id == id })
        }
        refreshSession()
    }

    private func persist() {
        do {
            try FileManager.default.createDirectory(at: storageURL.deletingLastPathComponent(),
                                                    withIntermediateDirectories: true)
            let bytes = try JSONEncoder.ilzam.encode(data)
            try bytes.write(to: storageURL, options: .atomic)
        } catch {
            // إبقاء الحالة بالذاكرة أفضل من إسقاط الجلسة بسبب خطأ تخزين عابر.
        }
    }

    private static func parseDay(_ key: String) -> Date? {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = .current
        f.dateFormat = "yyyy-MM-dd"
        return f.date(from: key)
    }
}

extension JSONEncoder {
    static var ilzam: JSONEncoder {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .millisecondsSince1970
        encoder.outputFormatting = [.sortedKeys]
        return encoder
    }
}

extension JSONDecoder {
    static var ilzam: JSONDecoder {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .millisecondsSince1970
        return decoder
    }
}

struct IlzamBackupDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.json] }
    var data: Data

    init(data: Data) { self.data = data }

    init(configuration: ReadConfiguration) throws {
        guard let bytes = configuration.file.regularFileContents else {
            throw CocoaError(.fileReadCorruptFile)
        }
        data = bytes
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: data)
    }
}
