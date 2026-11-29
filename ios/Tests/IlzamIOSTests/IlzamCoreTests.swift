import XCTest
@testable import IlzamIOS

final class IlzamCoreTests: XCTestCase {
    func testSessionEndTimeUsesPlannedDuration() {
        let start = Date(timeIntervalSince1970: 1_000)
        let session = StudySession(subject: "رياضيات", plannedMinutes: 25, startedAt: start)
        XCTAssertEqual(session.endsAt.timeIntervalSince(start), 1_500, accuracy: 0.001)
    }

    func testRankProgression() async {
        await MainActor.run {
            let store = IlzamStore()
            XCTAssertEqual(store.rank, "مبتدئ")
        }
    }

    func testNewSessionIsNotCompleted() {
        let session = StudySession(subject: "عربي", plannedMinutes: 45)
        XCTAssertFalse(session.completed)
        XCTAssertEqual(session.exits, 0)
    }
}
