import Foundation
import Combine

struct StudySession: Codable, Identifiable {
    var id: UUID
    var subject: String
    var plannedMinutes: Int
    var startedAt: Date
    var endsAt: Date
    var completed: Bool
    var exits: Int

    init(subject: String, plannedMinutes: Int, startedAt: Date = Date()) {
        self.id = UUID()
        self.subject = subject
        self.plannedMinutes = plannedMinutes
        self.startedAt = startedAt
        self.endsAt = startedAt.addingTimeInterval(TimeInterval(plannedMinutes * 60))
        self.completed = false
        self.exits = 0
    }
}

struct IlzamState: Codable {
    var sessions: [StudySession] = []
    var activeSession: StudySession?
    var debtMinutes = 0
    var points = 0
}

@MainActor
final class IlzamStore: ObservableObject {
    @Published private(set) var sessions: [StudySession] = []
    @Published private(set) var activeSession: StudySession?
    @Published private(set) var debtMinutes = 0
    @Published private(set) var points = 0

    private let storageKey = "ilzam.ios.state.v1"

    init() { restore() }

    var totalStudyMinutes: Int {
        sessions.filter(\.completed).reduce(0) { $0 + $1.plannedMinutes }
    }

    var rank: String {
        switch points {
        case 0..<50: "مبتدئ"
        case 50..<150: "ملتزم"
        case 150..<350: "منضبط"
        case 350..<700: "فولاذي"
        default: "أسطورة"
        }
    }

    func startSession(subject: String, minutes: Int) {
        guard activeSession == nil else { return }
        let allowed = min(360, max(1, minutes))
        let debtApplied = min(20, debtMinutes)
        debtMinutes -= debtApplied
        let session = StudySession(subject: subject, plannedMinutes: allowed + debtApplied)
        activeSession = session
        persist()
    }

    func recordEarlyExit() {
        guard var session = activeSession else { return }
        session.exits += 1
        debtMinutes = min(45, debtMinutes + 5)
        activeSession = nil
        sessions.insert(session, at: 0)
        persist()
    }

    func completeIfExpired(now: Date = Date()) {
        guard var session = activeSession, now >= session.endsAt else { return }
        session.completed = true
        activeSession = nil
        sessions.insert(session, at: 0)
        points += session.exits == 0 ? 15 : 5
        persist()
    }

    private func restore() {
        guard let data = UserDefaults.standard.data(forKey: storageKey),
              let state = try? JSONDecoder().decode(IlzamState.self, from: data) else { return }
        sessions = state.sessions
        activeSession = state.activeSession
        debtMinutes = state.debtMinutes
        points = state.points
        completeIfExpired()
    }

    private func persist() {
        let state = IlzamState(sessions: sessions, activeSession: activeSession,
                               debtMinutes: debtMinutes, points: points)
        guard let data = try? JSONEncoder().encode(state) else { return }
        UserDefaults.standard.set(data, forKey: storageKey)
    }
}
