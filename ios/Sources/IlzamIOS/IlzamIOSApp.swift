import SwiftUI

@main
struct IlzamIOSApp: App {
    @StateObject private var store = IlzamStore()

    var body: some Scene {
        WindowGroup {
            HomeView()
                .environmentObject(store)
                .preferredColorScheme(.dark)
        }
    }
}

struct HomeView: View {
    @EnvironmentObject private var store: IlzamStore
    @State private var minutes = 25
    @State private var selectedSubject = "رياضيات"

    private let subjects = ["رياضيات", "عربي", "تربية إسلامية", "تاريخ الأردن"]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    HStack {
                        VStack(alignment: .leading, spacing: 5) {
                            Text("إلزام").font(.system(size: 34, weight: .black, design: .rounded))
                            Text("لا تكذب على نفسك. ابدأ.").font(.subheadline).foregroundStyle(.secondary)
                        }
                        Spacer()
                        VStack(alignment: .trailing, spacing: 4) {
                            Text("\(store.totalStudyMinutes) دقيقة")
                                .font(.headline.monospacedDigit())
                            Text("إجمالي الدراسة").font(.caption).foregroundStyle(.secondary)
                        }
                    }

                    HStack(spacing: 12) {
                        metric("الدين", value: "\(store.debtMinutes) د", tint: .orange)
                        metric("النقاط", value: "\(store.points)", tint: .green)
                        metric("الرتبة", value: store.rank, tint: .red)
                    }

                    VStack(alignment: .leading, spacing: 12) {
                        Text("جلسة جديدة").font(.title2.bold())
                        Picker("المادة", selection: $selectedSubject) {
                            ForEach(subjects, id: \.self) { Text($0) }
                        }.pickerStyle(.menu)
                        HStack {
                            Text("المدة")
                            Spacer()
                            Text("\(minutes) دقيقة").font(.headline.monospacedDigit())
                        }
                        Slider(value: Binding(get: { Double(minutes) }, set: { minutes = Int($0) }), in: 10...90, step: 5)
                        Button {
                            store.startSession(subject: selectedSubject, minutes: minutes)
                        } label: {
                            Label("ابدأ جلسة الدراسة", systemImage: "timer")
                                .font(.headline).frame(maxWidth: .infinity).padding()
                                .background(Color(red: 1, green: 0.29, blue: 0.15))
                                .foregroundStyle(.black).clipShape(RoundedRectangle(cornerRadius: 12))
                        }
                        .disabled(store.activeSession != nil)
                    }
                    .padding().background(Color.white.opacity(0.06), in: RoundedRectangle(cornerRadius: 16))

                    if let session = store.activeSession {
                        ActiveSessionView(session: session)
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        Text("آخر الجلسات").font(.title2.bold())
                        if store.sessions.isEmpty {
                            Text("لسه ما في جلسات. أول جلسة بتبدأ السجل.")
                                .foregroundStyle(.secondary)
                        } else {
                            ForEach(store.sessions.prefix(8)) { item in
                                HStack {
                                    VStack(alignment: .leading) {
                                        Text(item.subject).font(.headline)
                                        Text(item.startedAt.formatted(date: .abbreviated, time: .shortened))
                                            .font(.caption).foregroundStyle(.secondary)
                                    }
                                    Spacer()
                                    Text("\(item.plannedMinutes) د").font(.headline.monospacedDigit())
                                    Image(systemName: item.completed ? "checkmark.circle.fill" : "circle")
                                        .foregroundStyle(item.completed ? .green : .secondary)
                                }.padding(.vertical, 7)
                            }
                        }
                    }
                }
                .padding()
            }
            .background(Color(red: 0.05, green: 0.047, blue: 0.043))
            .foregroundStyle(Color(red: 0.95, green: 0.91, blue: 0.84))
            .navigationBarHidden(true)
        }
    }

    private func metric(_ title: String, value: String, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.headline).foregroundStyle(tint).minimumScaleFactor(0.7).lineLimit(1)
        }.frame(maxWidth: .infinity, alignment: .leading)
            .padding(12).background(Color.white.opacity(0.06), in: RoundedRectangle(cornerRadius: 12))
    }
}

struct ActiveSessionView: View {
    @EnvironmentObject private var store: IlzamStore
    let session: StudySession
    @State private var now = Date()

    private var remaining: Int {
        max(0, Int(session.endsAt.timeIntervalSince(now)))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("الجلسة شغّالة").font(.title2.bold())
            Text(session.subject).foregroundStyle(.secondary)
            Text(String(format: "%02d:%02d", remaining / 60, remaining % 60))
                .font(.system(size: 48, weight: .black, design: .rounded).monospacedDigit())
            Button(role: .destructive) {
                store.recordEarlyExit()
            } label: {
                Text("إنهاء مبكر وتسجيل مخالفة").frame(maxWidth: .infinity).padding()
            }
            .background(Color.red.opacity(0.15), in: RoundedRectangle(cornerRadius: 10))
        }
        .padding().frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.white.opacity(0.06), in: RoundedRectangle(cornerRadius: 16))
        .task {
            while !Task.isCancelled {
                now = Date()
                if remaining == 0 { store.completeIfExpired() }
                try? await Task.sleep(for: .seconds(1))
            }
        }
    }
}
