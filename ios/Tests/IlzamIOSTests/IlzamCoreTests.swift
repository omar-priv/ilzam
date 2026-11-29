import XCTest
@testable import IlzamIOS

@MainActor
final class IlzamCoreTests: XCTestCase {
    private func makeStore() -> IlzamStore {
        let url = FileManager.default.temporaryDirectory
            .appendingPathComponent("IlzamTests-\(UUID().uuidString).json")
        return IlzamStore(storageURL: url)
    }

    private func finishedSession(minutes: Int, date: Date = Date(),
                                 exits: Int = 0, failed: Bool = false) -> StudySession {
        var session = StudySession(subject: "رياضيات", lesson: "اختبار",
                                   plannedMinutes: max(1, minutes), strict: false,
                                   startedAt: date)
        session.startedAt = date
        session.dateKey = StudySession.dayKey(date)
        session.doneMinutes = minutes
        session.finished = true
        session.failed = failed
        session.exits = exits
        return session
    }

    private func install(_ state: IlzamState, into store: IlzamStore) throws {
        let bytes = try JSONEncoder.ilzam.encode(state)
        XCTAssertTrue(store.restoreBackup(bytes))
    }

    func testSessionEndTimeUsesPlannedDuration() {
        let start = Date(timeIntervalSince1970: 1_000)
        let session = StudySession(subject: "رياضيات", lesson: "",
                                   plannedMinutes: 25, strict: false, startedAt: start)
        XCTAssertEqual(session.endsAt.timeIntervalSince(start), 1_500, accuracy: 0.001)
    }

    func testDebtIsCappedAtTwentyMinutesPerNextSession() throws {
        let store = makeStore()
        var state = IlzamState()
        state.debtMinutes = 50
        try install(state, into: store)
        store.startSession(subject: "عربي", lesson: "", minutes: 25, strict: false)
        XCTAssertEqual(store.activeSession?.plannedMinutes, 45)
        XCTAssertEqual(store.debtMinutes, 30)
    }

    func testDebtCannotExceedSixtyMinutesAfterViolation() throws {
        let store = makeStore()
        var state = IlzamState()
        state.debtMinutes = 58
        state.activeSession = StudySession(subject: "رياضيات", lesson: "",
                                           plannedMinutes: 25, strict: false)
        try install(state, into: store)
        store.recordBackgroundExit()
        XCTAssertEqual(store.debtMinutes, 60)
    }

    func testAndroidRankThresholdsArePreserved() throws {
        let expectations: [(Int, String)] = [
            (99, "مبتدئ"), (100, "ملتزم"), (300, "منضبط"),
            (600, "فولاذي"), (1000, "أسطورة")
        ]
        for (minutes, expectedRank) in expectations {
            let store = makeStore()
            var state = IlzamState()
            let oldDate = Calendar.current.date(byAdding: .day, value: -5, to: Date())!
            state.sessions = [finishedSession(minutes: minutes, date: oldDate)]
            try install(state, into: store)
            XCTAssertEqual(store.rank, expectedRank, "Incorrect rank at \(minutes) points")
        }
    }

    func testAndroidPointsFormulaIncludesMinuteBreakFailAndStreakTerms() throws {
        let store = makeStore()
        var state = IlzamState()
        state.sessions = [
            finishedSession(minutes: 60, date: Date(), exits: 2),
            finishedSession(minutes: 10, date: Date(), failed: true)
        ]
        state.breaks = 1
        state.breakMinutes = 5
        try install(state, into: store)
        XCTAssertEqual(store.points, 50)
    }

    func testStrictModePreventsEarlyAbandonAndAddsThreeDebtMinutes() {
        let store = makeStore()
        store.startSession(subject: "رياضيات", lesson: "", minutes: 20, strict: true)
        let abandoned = store.endSessionEarly()
        XCTAssertFalse(abandoned)
        XCTAssertNotNil(store.activeSession)
        XCTAssertEqual(store.debtMinutes, 3)
        XCTAssertEqual(store.failCount, 0)
    }

    func testNormalEarlyAbandonCreatesFailedRecordAndFiveDebtMinutes() {
        let store = makeStore()
        store.startSession(subject: "عربي", lesson: "", minutes: 20, strict: false)
        let abandoned = store.endSessionEarly()
        XCTAssertTrue(abandoned)
        XCTAssertNil(store.activeSession)
        XCTAssertEqual(store.failCount, 1)
        XCTAssertEqual(store.debtMinutes, 5)
    }

    func testSessionPointsMatchAndroidCleanAndPhotoBonuses() {
        var session = finishedSession(minutes: 30)
        session.photoAfter = Data([1, 2, 3])
        XCTAssertTrue(session.isClean)
        XCTAssertEqual(session.sessionPoints, 50)
        session.exits = 1
        XCTAssertFalse(session.isClean)
        XCTAssertEqual(session.sessionPoints, 30)
    }

    func testBackupRoundTripPreservesRecordsAndProofImages() throws {
        let store = makeStore()
        var state = IlzamState()
        var session = finishedSession(minutes: 42)
        session.photoBefore = Data([0, 1, 2, 255])
        session.photoAfter = Data([9, 8, 7])
        session.note = "مراجعة اختبار"
        state.sessions = [session]
        state.subjects = ["رياضيات", "فيزياء"]
        state.debtMinutes = 12
        try install(state, into: store)
        let exported = try XCTUnwrap(store.backupData())
        let restored = makeStore()
        XCTAssertTrue(restored.restoreBackup(exported))
        XCTAssertEqual(restored.sessions.first?.photoBefore, Data([0, 1, 2, 255]))
        XCTAssertEqual(restored.sessions.first?.photoAfter, Data([9, 8, 7]))
        XCTAssertEqual(restored.sessions.first?.note, "مراجعة اختبار")
        XCTAssertEqual(restored.subjects, ["رياضيات", "فيزياء"])
        XCTAssertEqual(restored.debtMinutes, 12)
    }

    func testCompletedMinutesAndStreakIgnoreThreeOrMoreExits() throws {
        let store = makeStore()
        var state = IlzamState()
        state.sessions = [finishedSession(minutes: 30, date: Date(), exits: 3)]
        try install(state, into: store)
        XCTAssertEqual(store.totalStudyMinutes, 30)
        XCTAssertEqual(store.streak, 0)
        XCTAssertEqual(store.brokenStreakSessions, 1)
    }
}
