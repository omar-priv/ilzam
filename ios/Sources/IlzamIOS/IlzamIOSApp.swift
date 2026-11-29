import SwiftUI
import PhotosUI
import UniformTypeIdentifiers
import UIKit
import UserNotifications

@main
struct IlzamIOSApp: App {
    @StateObject private var store = IlzamStore()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(store)
                .preferredColorScheme(.dark)
                .environment(\.layoutDirection, .rightToLeft)
        }
    }
}

private enum IlzamStyle {
    static let background = Color(red: 0.055, green: 0.052, blue: 0.048)
    static let panel = Color(red: 0.105, green: 0.098, blue: 0.087)
    static let accent = Color(red: 1.0, green: 0.36, blue: 0.20)
    static let muted = Color.white.opacity(0.58)
    static let green = Color(red: 0.35, green: 0.80, blue: 0.55)
    static let red = Color(red: 1.0, green: 0.33, blue: 0.30)
}

struct RootView: View {
    @EnvironmentObject private var store: IlzamStore
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        TabView {
            HomeView()
                .tabItem { Label("الرئيسية", systemImage: "house.fill") }
            HistoryView()
                .tabItem { Label("السجل", systemImage: "clock.arrow.circlepath") }
            StatisticsView()
                .tabItem { Label("إحصائيات", systemImage: "chart.bar.fill") }
            SettingsView()
                .tabItem { Label("الإعدادات", systemImage: "slider.horizontal.3") }
        }
        .tint(IlzamStyle.accent)
        .onChange(of: scenePhase) { phase in
            switch phase {
            case .background:
                store.sceneDidEnterBackground()
            case .active:
                store.sceneDidBecomeActive()
            default:
                break
            }
        }
        .sheet(item: $store.pendingReview) { session in
            ReviewView(session: session)
                .environmentObject(store)
        }
        .background(IlzamStyle.background)
    }
}

struct HomeView: View {
    @EnvironmentObject private var store: IlzamStore
    @State private var selectedSubject = "رياضيات"
    @State private var lesson = ""
    @State private var minutes = 25.0
    @State private var strict = false
    @State private var beforeItem: PhotosPickerItem?
    @State private var beforePhoto: Data?
    @State private var errorMessage = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    header
                    statsStrip
                    goalCard
                    if let active = store.activeSession {
                        ActiveSessionView(session: active)
                    } else {
                        newSessionCard
                    }
                    challengeCard
                    Text(store.motivationalMessage)
                        .font(.subheadline)
                        .foregroundStyle(IlzamStyle.muted)
                        .frame(maxWidth: .infinity, alignment: .center)
                        .padding(.vertical, 8)
                }
                .padding(16)
            }
            .background(IlzamStyle.background.ignoresSafeArea())
            .navigationBarHidden(true)
            .onAppear {
                if !store.subjects.contains(selectedSubject) {
                    selectedSubject = store.subjects.first ?? ""
                }
            }
            .onChange(of: beforeItem) { item in
                Task {
                    if let bytes = try? await item?.loadTransferable(type: Data.self) {
                        beforePhoto = compressedPhotoData(bytes)
                    }
                }
            }
            .alert("تنبيه", isPresented: Binding(
                get: { !errorMessage.isEmpty },
                set: { if !$0 { errorMessage = "" } }
            )) {
                Button("تمام", role: .cancel) { errorMessage = "" }
            } message: {
                Text(errorMessage)
            }
        }
    }

    private var header: some View {
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 5) {
                Text("إلزام")
                    .font(.system(size: 36, weight: .black, design: .rounded))
                    .foregroundStyle(.white)
                Text("لا تكذب على نفسك. ابدأ.")
                    .font(.subheadline)
                    .foregroundStyle(IlzamStyle.muted)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 4) {
                Text(store.rank)
                    .font(.headline)
                    .foregroundStyle(IlzamStyle.accent)
                Text("\(store.points) نقطة")
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(IlzamStyle.muted)
            }
            .padding(12)
            .background(IlzamStyle.panel, in: RoundedRectangle(cornerRadius: 14))
        }
    }

    private var statsStrip: some View {
        HStack(spacing: 9) {
            MetricCard(title: "الدين", value: "\(store.debtMinutes) د", tint: .orange)
            MetricCard(title: "السلسلة", value: "\(store.streak) يوم", tint: IlzamStyle.green)
            MetricCard(title: "الدراسة", value: shortDuration(store.totalStudyMinutes), tint: IlzamStyle.accent)
        }
    }

    private var goalCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("هدف اليوم").font(.headline)
                Spacer()
                Text("\(store.minutesToday) / \(store.dailyGoal) دقيقة")
                    .font(.subheadline.monospacedDigit())
                    .foregroundStyle(IlzamStyle.accent)
            }
            ProgressView(value: min(1, Double(store.minutesToday) / Double(max(1, store.dailyGoal))))
                .tint(IlzamStyle.accent)
            HStack {
                Text("رتبتك: \(store.rank)")
                Spacer()
                Text("أفضل سلسلة: \(store.bestStreak) يوم")
            }
            .font(.caption)
            .foregroundStyle(IlzamStyle.muted)
        }
        .ilzamPanel()
    }

    private var newSessionCard: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Text("جلسة جديدة").font(.title3.bold())
                Spacer()
                Image(systemName: "timer").foregroundStyle(IlzamStyle.accent)
            }
            Picker("المادة", selection: $selectedSubject) {
                ForEach(store.subjects, id: \.self) { subject in
                    Text(subject).tag(subject)
                }
            }
            .pickerStyle(.menu)
            .tint(.white)

            TextField("اسم الدرس (اختياري)", text: $lesson)
                .textFieldStyle(.roundedBorder)

            HStack {
                Text("المدة")
                Spacer()
                Text("\(Int(minutes)) دقيقة")
                    .font(.headline.monospacedDigit())
                    .foregroundStyle(IlzamStyle.accent)
            }
            Slider(value: $minutes, in: 10...90, step: 5)
                .tint(IlzamStyle.accent)

            Toggle(isOn: $strict) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("الوضع الصارم")
                    Text("محاولة الاستسلام قبل نصف الوقت عليها دين إضافي")
                        .font(.caption)
                        .foregroundStyle(IlzamStyle.muted)
                }
            }
            .tint(IlzamStyle.accent)

            PhotosPicker(selection: $beforeItem, matching: .images) {
                Label(beforePhoto == nil ? "أضف صورة قبل الدراسة (اختياري)" : "تم اختيار صورة قبل الدراسة",
                      systemImage: beforePhoto == nil ? "camera" : "checkmark.circle.fill")
                    .font(.subheadline)
            }
            .tint(IlzamStyle.muted)

            if beforePhoto != nil {
                Label("الصورة محفوظة داخل التطبيق مع سجل الجلسة", systemImage: "lock.fill")
                    .font(.caption)
                    .foregroundStyle(IlzamStyle.green)
            }

            Button {
                guard !store.subjects.isEmpty else {
                    errorMessage = "أضف مادة أولاً من الإعدادات."
                    return
                }
                store.startSession(subject: selectedSubject,
                                   lesson: lesson.trimmingCharacters(in: .whitespacesAndNewlines),
                                   minutes: Int(minutes), strict: strict,
                                   photoBefore: beforePhoto)
                lesson = ""
                beforeItem = nil
                beforePhoto = nil
            } label: {
                Label("ابدأ جلسة الدراسة", systemImage: "play.fill")
                    .font(.headline)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 15)
                    .background(IlzamStyle.accent, in: RoundedRectangle(cornerRadius: 13))
                    .foregroundStyle(.black)
            }
            .disabled(store.activeSession != nil)
        }
        .ilzamPanel()
    }

    private var challengeCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("تحدّي ٧ أيام").font(.headline)
                Spacer()
                if store.challengeIsActive {
                    Text("\(store.challengeDoneDays)/7")
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(IlzamStyle.green)
                }
            }
            if store.challengeDays.isEmpty || !store.challengeIsActive {
                Text("التزم بحد أدنى نصف هدفك اليومي، لمدة سبعة أيام.")
                    .font(.caption)
                    .foregroundStyle(IlzamStyle.muted)
                Button("ابدأ التحدّي") { store.startChallenge() }
                    .buttonStyle(.borderedProminent)
                    .tint(IlzamStyle.accent)
            } else {
                HStack(spacing: 7) {
                    ForEach(store.challengeDays) { day in
                        VStack(spacing: 5) {
                            Text(String(day.id + 1))
                                .font(.caption.bold())
                            Circle()
                                .fill(day.status == 1 ? IlzamStyle.green : (day.status == 3 ? IlzamStyle.accent : Color.white.opacity(0.14)))
                                .frame(height: 25)
                            Text("\(day.minutes)")
                                .font(.system(size: 9, design: .rounded).monospacedDigit())
                                .foregroundStyle(IlzamStyle.muted)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
                Button("إعادة ضبط التحدّي", role: .destructive) { store.clearChallenge() }
                    .font(.caption)
            }
        }
        .ilzamPanel()
    }
}

struct ActiveSessionView: View {
    @EnvironmentObject private var store: IlzamStore
    let session: StudySession
    @State private var remaining = 0.0
    @State private var afterItem: PhotosPickerItem?
    @State private var confirmGiveUp = false
    @State private var strictWarning = false
    @State private var showPauseInfo = false

    private var progress: Double {
        let total = max(1, session.plannedMinutes * 60)
        return min(1, max(0, 1 - remaining / Double(total)))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text("الجلسة شغّالة").font(.title2.bold())
                    Text(session.subject + (session.lesson.isEmpty ? "" : " · " + session.lesson))
                        .font(.subheadline)
                        .foregroundStyle(IlzamStyle.muted)
                }
                Spacer()
                Text(session.strict ? "STRICT" : "FOCUS")
                    .font(.caption2.bold().monospaced())
                    .foregroundStyle(IlzamStyle.accent)
            }

            Text(clock(remaining))
                .font(.system(size: 52, weight: .black, design: .rounded).monospacedDigit())
                .frame(maxWidth: .infinity)
                .padding(.vertical, 5)
                .contentTransition(.numericText())

            ProgressView(value: progress).tint(IlzamStyle.accent)

            HStack {
                Label("خروج \(session.exits)", systemImage: "rectangle.portrait.and.arrow.right")
                Spacer()
                Text("\(session.plannedMinutes) دقيقة مخططة")
            }
            .font(.caption)
            .foregroundStyle(IlzamStyle.muted)

            Button {
                store.togglePhoneAway()
            } label: {
                Label(store.activeSession?.phoneAway == true ? "التلفون بعيد ✓" : "علّمت إنك بعّدت التلفون",
                      systemImage: store.activeSession?.phoneAway == true ? "checkmark.circle.fill" : "iphone.slash")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            .tint(store.activeSession?.phoneAway == true ? IlzamStyle.green : .white)

            PhotosPicker(selection: $afterItem, matching: .images) {
                Label("أضف صورة بعد الدراسة", systemImage: "camera")
            }
            .onChange(of: afterItem) { item in
                Task {
                    if let bytes = try? await item?.loadTransferable(type: Data.self) {
                        store.setAfterPhoto(compressedPhotoData(bytes))
                    }
                }
            }

            if store.activeSession?.photoAfter != nil {
                Label("تم حفظ صورة النهاية", systemImage: "checkmark.seal.fill")
                    .font(.caption)
                    .foregroundStyle(IlzamStyle.green)
            }

            if session.pausedAtUptime != nil {
                Button("استئناف المؤقّت") { store.resumeSession() }
                    .buttonStyle(.borderedProminent)
                    .tint(IlzamStyle.green)
            } else {
                Button("إيقاف مؤقّت مؤقتاً") {
                    store.pauseSession()
                    showPauseInfo = true
                }
                .buttonStyle(.bordered)
            }

            Button(role: .destructive) {
                confirmGiveUp = true
            } label: {
                Text("إنهاء مبكر").frame(maxWidth: .infinity)
            }
            .confirmationDialog("متأكد إنك بدك تنهي الجلسة؟", isPresented: $confirmGiveUp) {
                Button("استسلام وتسجيل الجلسة فاشلة", role: .destructive) {
                    let ended = store.endSessionEarly()
                    if !ended { strictWarning = true }
                }
                Button("كمّل الدراسة", role: .cancel) { }
            } message: {
                Text(session.strict
                     ? "بالوضع الصارم ما بتقدر تستسلم قبل مرور نصف الوقت. كل محاولة مبكرة عليها ٣ دقائق دين."
                     : "رح تُسجّل الجلسة فاشلة، وينضاف ٥ دقائق دين للجلسة الجاية.")
            }
            .alert("الوضع الصارم", isPresented: $strictWarning) {
                Button("فهمت", role: .cancel) { }
            } message: {
                Text("ما مرّ نصف وقت الجلسة. انضافت ٣ دقائق دين على محاولتك.")
            }
            .alert("ملاحظة", isPresented: $showPauseInfo) {
                Button("تمام", role: .cancel) { }
            } message: {
                Text("المؤقّت متوقف مؤقتاً. استأنفه لما ترجع للدراسة.")
            }
        }
        .ilzamPanel()
        .task(id: session.id) {
            while !Task.isCancelled {
                store.refreshSession()
                if let current = store.activeSession {
                    remaining = current.remainingSeconds()
                } else {
                    remaining = 0
                    break
                }
                try? await Task.sleep(nanoseconds: 1_000_000_000)
            }
        }
        .onAppear { remaining = session.remainingSeconds() }
    }
}

struct HistoryView: View {
    @EnvironmentObject private var store: IlzamStore
    @State private var selected: StudySession?

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(spacing: 10) {
                    if store.sessions.isEmpty {
                        VStack(spacing: 10) {
                                Image(systemName: "book.closed").font(.largeTitle).foregroundStyle(IlzamStyle.muted)
                                Text("لسه ما في جلسات").font(.headline)
                                Text("أول جلسة بتبدأ سجلّك.").font(.caption).foregroundStyle(IlzamStyle.muted)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.top, 60)
                    } else {
                        HStack {
                            Text("كل الجلسات").font(.title2.bold())
                            Spacer()
                            Text("\(store.sessions.count) جلسة")
                                .font(.caption).foregroundStyle(IlzamStyle.muted)
                        }
                        ForEach(store.sessions.sorted(by: { $0.startedAt > $1.startedAt })) { session in
                            Button { selected = session } label: {
                                HistoryRow(session: session)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
                .padding(16)
            }
            .background(IlzamStyle.background.ignoresSafeArea())
            .navigationTitle("سجلّ الدراسة")
            .sheet(item: $selected) { session in
                SessionDetailView(session: session)
            }
        }
    }
}

private struct HistoryRow: View {
    let session: StudySession

    var body: some View {
        HStack(spacing: 12) {
            photoThumb
            VStack(alignment: .leading, spacing: 5) {
                Text(session.subject + (session.lesson.isEmpty ? "" : " · " + session.lesson))
                    .font(.headline)
                    .lineLimit(1)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text(session.startedAt.formatted(date: .abbreviated, time: .shortened))
                    .font(.caption)
                    .foregroundStyle(IlzamStyle.muted)
                Text(session.failed ? "فاشلة · \(session.doneMinutes) دقيقة" : "اكتملت · \(session.doneMinutes) دقيقة")
                    .font(.caption)
                    .foregroundStyle(session.failed ? IlzamStyle.red : IlzamStyle.green)
            }
            Spacer(minLength: 0)
            Image(systemName: session.failed ? "xmark.circle.fill" : "checkmark.circle.fill")
                .foregroundStyle(session.failed ? IlzamStyle.red : IlzamStyle.green)
        }
        .padding(12)
        .background(IlzamStyle.panel, in: RoundedRectangle(cornerRadius: 13))
    }

    @ViewBuilder private var photoThumb: some View {
        if let bytes = session.photoAfter ?? session.photoBefore,
           let image = UIImage(data: bytes) {
            Image(uiImage: image)
                .resizable().scaledToFill()
                .frame(width: 54, height: 54)
                .clipShape(RoundedRectangle(cornerRadius: 9))
        } else {
            RoundedRectangle(cornerRadius: 9)
                .fill(Color.white.opacity(0.07))
                .frame(width: 54, height: 54)
                .overlay(Image(systemName: "book").foregroundStyle(IlzamStyle.muted))
        }
    }
}

private struct SessionDetailView: View {
    let session: StudySession
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(session.subject).font(.largeTitle.bold())
                    if !session.lesson.isEmpty { Text(session.lesson).foregroundStyle(IlzamStyle.muted) }
                    HStack {
                        detail("المدة", "\(session.doneMinutes) دقيقة")
                        detail("النقاط", "+\(session.sessionPoints)")
                        detail("الخروج", "\(session.exits)")
                    }
                    Text(session.failed ? "جلسة فاشلة" : "جلسة مكتملة")
                        .font(.headline)
                        .foregroundStyle(session.failed ? IlzamStyle.red : IlzamStyle.green)
                    if session.photoBefore != nil || session.photoAfter != nil {
                        HStack(spacing: 10) {
                            proofImage(session.photoBefore, title: "قبل")
                            proofImage(session.photoAfter, title: "بعد")
                        }
                    }
                    if session.qDone > 0 {
                        Text("المراجعة").font(.headline)
                        Text("أنهيت المطلوب: \(answer(session.qDone))")
                        Text("فهمت الدرس: \(answer(session.qUnderstood))")
                        Text("احتجت وقت زيادة: \(answer(session.qMoreTime))")
                        if !session.reason.isEmpty { Text("السبب: \(session.reason)") }
                    }
                    if !session.note.isEmpty { Text("ملاحظتك: \(session.note)") }
                    if !session.systemNote.isEmpty { Text("ملاحظة النظام: \(session.systemNote)").foregroundStyle(IlzamStyle.muted) }
                    Text("بدأت: \(session.startedAt.formatted(date: .complete, time: .shortened))")
                        .font(.caption).foregroundStyle(IlzamStyle.muted)
                }
                .padding(18)
            }
            .background(IlzamStyle.background.ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("إغلاق") { dismiss() }
                }
            }
        }
    }

    private func detail(_ title: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 5) {
            Text(title).font(.caption).foregroundStyle(IlzamStyle.muted)
            Text(value).font(.headline)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(10)
        .background(IlzamStyle.panel, in: RoundedRectangle(cornerRadius: 10))
    }

    @ViewBuilder private func proofImage(_ bytes: Data?, title: String) -> some View {
        VStack(alignment: .leading) {
            Text(title).font(.caption).foregroundStyle(IlzamStyle.muted)
            if let bytes, let image = UIImage(data: bytes) {
                Image(uiImage: image).resizable().scaledToFit().clipShape(RoundedRectangle(cornerRadius: 10))
            } else {
                RoundedRectangle(cornerRadius: 10)
                    .fill(Color.white.opacity(0.06))
                    .frame(height: 110)
                    .overlay(Text("بدون صورة").font(.caption).foregroundStyle(IlzamStyle.muted))
            }
        }
        .frame(maxWidth: .infinity)
    }

    private func answer(_ value: Int) -> String {
        value == 1 ? "نعم" : (value == 2 ? "لا" : "لم تتم الإجابة")
    }
}

struct StatisticsView: View {
    @EnvironmentObject private var store: IlzamStore

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text("الصورة الكبيرة").font(.title2.bold())
                    LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                        MetricCard(title: "إجمالي الدراسة", value: shortDuration(store.totalStudyMinutes), tint: IlzamStyle.accent)
                        MetricCard(title: "جلسات ناجحة", value: "\(store.successCount)", tint: IlzamStyle.green)
                        MetricCard(title: "جلسات فاشلة", value: "\(store.failCount)", tint: IlzamStyle.red)
                        MetricCard(title: "جلسات نظيفة", value: "\(store.cleanCount)", tint: .cyan)
                        MetricCard(title: "مجموع الخروجات", value: "\(store.totalExits)", tint: .orange)
                        MetricCard(title: "أفضل سلسلة", value: "\(store.bestStreak) يوم", tint: .purple)
                    }
                    VStack(alignment: .leading, spacing: 12) {
                        Text("آخر ٧ أيام").font(.headline)
                        let values = store.sevenDayStats
                        let maxValue = max(1, values.map(\.minutes).max() ?? 1)
                        HStack(alignment: .bottom, spacing: 9) {
                            ForEach(Array(values.indices), id: \.self) { index in
                                let item = values[index]
                                VStack(spacing: 6) {
                                    Text(item.minutes == 0 ? "—" : "\(item.minutes)")
                                        .font(.system(size: 10, weight: .medium).monospacedDigit())
                                        .foregroundStyle(IlzamStyle.muted)
                                    RoundedRectangle(cornerRadius: 5)
                                        .fill(IlzamStyle.accent.opacity(item.minutes == 0 ? 0.18 : 0.95))
                                        .frame(height: max(5, 100 * CGFloat(item.minutes) / CGFloat(maxValue)))
                                    Text(item.label).font(.caption2).foregroundStyle(IlzamStyle.muted)
                                }
                                .frame(maxWidth: .infinity)
                            }
                        }
                        .frame(height: 140, alignment: .bottom)
                    }
                    .ilzamPanel()

                    VStack(alignment: .leading, spacing: 10) {
                        Text("حسب المادة").font(.headline)
                        if store.subjectTotals.isEmpty {
                            Text("لسه ما في بيانات كافية.").font(.caption).foregroundStyle(IlzamStyle.muted)
                        } else {
                            ForEach(store.subjectTotals, id: \.subject) { item in
                                VStack(alignment: .leading, spacing: 5) {
                                    HStack {
                                        Text(item.subject)
                                        Spacer()
                                        Text(shortDuration(item.minutes)).foregroundStyle(IlzamStyle.muted)
                                    }
                                    ProgressView(value: Double(item.minutes) / Double(max(1, store.totalStudyMinutes)))
                                        .tint(IlzamStyle.accent)
                                }
                            }
                        }
                    }
                    .ilzamPanel()

                    VStack(alignment: .leading, spacing: 8) {
                        Text("الرتبة والتقدّم").font(.headline)
                        HStack {
                            Text(store.rank).font(.title3.bold()).foregroundStyle(IlzamStyle.accent)
                            Spacer()
                            Text(store.rankNext == store.rankFloor ? "أعلى رتبة" : "\(store.points) / \(store.rankNext)")
                                .font(.caption.monospacedDigit()).foregroundStyle(IlzamStyle.muted)
                        }
                        ProgressView(value: store.rankProgress).tint(IlzamStyle.green)
                        Text("نقاطك حسب قواعد إلزام: دقائق الدراسة − العقوبات + مكافأة السلسلة.")
                            .font(.caption).foregroundStyle(IlzamStyle.muted)
                    }
                    .ilzamPanel()
                }
                .padding(16)
            }
            .background(IlzamStyle.background.ignoresSafeArea())
            .navigationTitle("إحصائيات")
        }
    }
}

struct SettingsView: View {
    @EnvironmentObject private var store: IlzamStore
    @State private var newSubject = ""
    @State private var goal = 60.0
    @State private var dream = ""
    @State private var tone = 0
    @State private var reminderTime = Date()
    @State private var showExporter = false
    @State private var showImporter = false
    @State private var showReset = false
    @State private var feedback = ""
    @State private var exportDocument = IlzamBackupDocument(data: Data())

    var body: some View {
        NavigationStack {
            Form {
                Section("هدفك اليومي") {
                    HStack {
                        Text("الهدف")
                        Spacer()
                        Text("\(Int(goal)) دقيقة").foregroundStyle(IlzamStyle.accent)
                    }
                    Slider(value: $goal, in: 15...240, step: 15)
                    Button("حفظ الهدف") { store.setDailyGoal(Int(goal)) }
                }

                Section("المواد") {
                    ForEach(store.subjects, id: \.self) { subject in
                        HStack {
                            Text(subject)
                            Spacer()
                            Button(role: .destructive) { store.removeSubject(subject) } label: {
                                Image(systemName: "trash")
                            }
                            .disabled(store.subjects.count <= 1)
                        }
                    }
                    HStack {
                        TextField("مادة جديدة", text: $newSubject)
                        Button("إضافة") {
                            store.addSubject(newSubject)
                            newSubject = ""
                        }
                        .disabled(newSubject.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                }

                Section("التذكير اليومي") {
                    Toggle("ذكّرني أدرس كل يوم", isOn: Binding(
                        get: { store.reminderEnabled },
                        set: { enabled in applyReminder(enabled: enabled) }
                    ))
                    DatePicker("وقت التذكير", selection: $reminderTime, displayedComponents: .hourAndMinute)
                        .disabled(!store.reminderEnabled)
                    Button("حفظ وقت التذكير") {
                        applyReminder(enabled: store.reminderEnabled)
                    }
                    .disabled(!store.reminderEnabled)
                    Text("التذكير إشعار محلي على الجهاز، ويحتاج السماح بالإشعارات من iOS.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                Section("الدافع") {
                    TextField("شو هدفك اللي بتدرس عشانه؟", text: $dream, axis: .vertical)
                        .lineLimit(2...4)
                    Button("حفظ الهدف") { store.setDream(dream) }
                    Picker("نبرة الرسائل", selection: $tone) {
                        Text("متوازنة").tag(0)
                        Text("صارمة").tag(1)
                        Text("هادئة").tag(2)
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: tone) { store.setTone($0) }
                }

                Section("تحدّي ٧ أيام") {
                    if store.challengeIsActive {
                        Text("أنجزت \(store.challengeDoneDays) من ٧ أيام.")
                        Button("إلغاء التحدّي", role: .destructive) { store.clearChallenge() }
                    } else {
                        Button("ابدأ تحدّي جديد") { store.startChallenge() }
                    }
                }

                Section("البيانات والنسخ الاحتياطي") {
                    Button {
                        if let bytes = store.backupData() {
                            exportDocument = IlzamBackupDocument(data: bytes)
                            showExporter = true
                        } else {
                            feedback = "تعذّر إنشاء النسخة الاحتياطية."
                        }
                    } label: {
                        Label("تصدير نسخة احتياطية", systemImage: "square.and.arrow.up")
                    }
                    Button {
                        showImporter = true
                    } label: {
                        Label("استعادة نسخة احتياطية", systemImage: "square.and.arrow.down")
                    }
                    Text("النسخة تشمل السجل والإعدادات وصور الإثبات. الملف محفوظ محلياً وتختار أنت مكان مشاركته.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Button("مسح كل البيانات", role: .destructive) { showReset = true }
                }

                Section("التركيز على iPhone") {
                    Label("إلزام لا يستطيع على iOS مراقبة كل التطبيقات أو منع إغلاق التطبيق مثل خدمة إمكانية الوصول في أندرويد.", systemImage: "info.circle")
                        .font(.footnote)
                    Text("حجب التطبيقات يحتاج Family Controls / Screen Time entitlement وموافقة Apple واختباراً على جهاز حقيقي. لذلك الحجب غير مفعّل في هذا البناء، ولا يتم الادعاء بأنه يعمل.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                    Label("الخروج من التطبيق أثناء جلسة نشطة يُسجّل كمحاولة خروج عند الرجوع، لكنه لا يمنع فتح التطبيقات الأخرى.", systemImage: "exclamationmark.shield")
                        .font(.footnote)
                }

                Section("عن إلزام") {
                    LabeledContent("الإصدار", value: "iOS Preview")
                    LabeledContent("التخزين", value: "محلي على الجهاز")
                    LabeledContent("الرتب", value: "مطابقة لقواعد Android")
                    Text("لا يوجد حساب أو مزامنة سحابية. احتفظ بنسخة احتياطية لنقل بياناتك بين الأجهزة.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            .scrollContentBackground(.hidden)
            .background(IlzamStyle.background)
            .navigationTitle("الإعدادات")
            .onAppear {
                goal = Double(store.dailyGoal)
                dream = store.dream
                tone = store.tone
                var parts = DateComponents()
                parts.hour = store.reminderHour
                parts.minute = store.reminderMinute
                reminderTime = Calendar.current.date(from: parts) ?? Date()
            }
            .fileExporter(isPresented: $showExporter, document: exportDocument,
                          contentType: .json, defaultFilename: "ilzam-backup") { result in
                switch result {
                case .success: feedback = "تم تجهيز النسخة الاحتياطية."
                case .failure: feedback = "تعذّر تصدير الملف."
                }
            }
            .fileImporter(isPresented: $showImporter, allowedContentTypes: [.json],
                          allowsMultipleSelection: false) { result in
                do {
                    let url = try result.get().first!
                    let accessed = url.startAccessingSecurityScopedResource()
                    defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                    let bytes = try Data(contentsOf: url)
                    feedback = store.restoreBackup(bytes) ? "تم استرجاع البيانات." : "الملف غير صالح أو ليس نسخة إلزام."
                } catch {
                    feedback = "فشل استيراد النسخة الاحتياطية."
                }
            }
            .confirmationDialog("مسح كل بيانات إلزام؟", isPresented: $showReset, titleVisibility: .visible) {
                Button("امسح كل شيء", role: .destructive) { store.resetAll(); feedback = "تم مسح البيانات المحلية." }
                Button("إلغاء", role: .cancel) { }
            } message: {
                Text("هذا الإجراء لا يمكن التراجع عنه. صدّر نسخة احتياطية أولاً.")
            }
            .alert("إلزام", isPresented: Binding(get: { !feedback.isEmpty }, set: { if !$0 { feedback = "" } })) {
                Button("تمام", role: .cancel) { feedback = "" }
            } message: {
                Text(feedback)
            }
        }
    }

    private func applyReminder(enabled: Bool) {
        let center = UNUserNotificationCenter.current()
        guard enabled else {
            center.removePendingNotificationRequests(withIdentifiers: ["ilzam.daily.reminder"])
            store.setReminder(enabled: false, hour: store.reminderHour, minute: store.reminderMinute)
            feedback = "تم إيقاف التذكير اليومي."
            return
        }
        let components = Calendar.current.dateComponents([.hour, .minute], from: reminderTime)
        let hour = components.hour ?? 19
        let minute = components.minute ?? 0
        Task {
            do {
                let allowed = try await center.requestAuthorization(options: [.alert, .sound, .badge])
                guard allowed else {
                    store.setReminder(enabled: false, hour: hour, minute: minute)
                    feedback = "الإشعارات مرفوضة من إعدادات iPhone. فعّلها ثم جرّب مرة ثانية."
                    return
                }
                let content = UNMutableNotificationContent()
                content.title = "إلزام"
                content.body = "وقت الدراسة. افتح مادتك وابدأ خطوة جديدة نحو هدفك."
                content.sound = .default
                var time = DateComponents()
                time.hour = hour
                time.minute = minute
                let trigger = UNCalendarNotificationTrigger(dateMatching: time, repeats: true)
                let request = UNNotificationRequest(identifier: "ilzam.daily.reminder",
                                                    content: content, trigger: trigger)
                try await center.add(request)
                store.setReminder(enabled: true, hour: hour, minute: minute)
                feedback = String(format: "تم تفعيل التذكير يومياً الساعة %02d:%02d.", hour, minute)
            } catch {
                store.setReminder(enabled: false, hour: hour, minute: minute)
                feedback = "تعذّر جدولة التذكير. تأكد من صلاحية الإشعارات."
            }
        }
    }
}

private struct ReviewView: View {
    @EnvironmentObject private var store: IlzamStore
    @Environment(\.dismiss) private var dismiss
    let session: StudySession
    @State private var qDone = 0
    @State private var qUnderstood = 0
    @State private var qMore = 0
    @State private var reason = ""
    @State private var note = ""

    private let reasons = ["تشتت", "تعب", "التلفون", "ما كان عندي خلق", "ظرف طارئ", "المادة صعبة"]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 17) {
                    VStack(alignment: .leading, spacing: 5) {
                        Text("لا تكذب على نفسك").font(.title.bold())
                        Text(session.failed
                             ? "الجلسة انحسبت فاشلة. شو صار؟"
                             : "أنجزت \(session.doneMinutes) دقيقة في \(session.subject). هلق المراجعة:")
                            .font(.subheadline).foregroundStyle(IlzamStyle.muted)
                    }
                    QuestionRow(title: "أنهيت اللي خططت له؟", value: $qDone)
                    QuestionRow(title: "فهمت الدرس؟", value: $qUnderstood)
                    QuestionRow(title: "احتجت وقت زيادة؟", value: $qMore)

                    if session.failed {
                        Text("سبب الفشل").font(.headline)
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 8) {
                            ForEach(reasons, id: \.self) { item in
                                Button {
                                    reason = reason == item ? "" : item
                                } label: {
                                    Text(item)
                                        .font(.subheadline)
                                        .frame(maxWidth: .infinity)
                                        .padding(10)
                                        .background(reason == item ? IlzamStyle.accent.opacity(0.28) : IlzamStyle.panel,
                                                    in: RoundedRectangle(cornerRadius: 9))
                                        .overlay(RoundedRectangle(cornerRadius: 9)
                                            .stroke(reason == item ? IlzamStyle.accent : Color.clear, lineWidth: 1))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        Text("ملاحظة سريعة (اختياري)").font(.headline)
                        TextEditor(text: $note)
                            .frame(minHeight: 85)
                            .scrollContentBackground(.hidden)
                            .padding(7)
                            .background(IlzamStyle.panel, in: RoundedRectangle(cornerRadius: 10))
                    }

                    Button {
                        store.saveReview(sessionID: session.id, qDone: qDone,
                                         qUnderstood: qUnderstood, qMoreTime: qMore,
                                         reason: reason, note: note.trimmingCharacters(in: .whitespacesAndNewlines))
                        dismiss()
                    } label: {
                        Text("احفظ المراجعة")
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding(14)
                            .background(IlzamStyle.accent, in: RoundedRectangle(cornerRadius: 12))
                            .foregroundStyle(.black)
                    }
                    Button("تخطّى") {
                        store.skipReview()
                        dismiss()
                    }
                    .frame(maxWidth: .infinity)
                    .foregroundStyle(IlzamStyle.muted)
                }
                .padding(18)
            }
            .background(IlzamStyle.background.ignoresSafeArea())
            .navigationTitle("مراجعة الجلسة")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("إغلاق") {
                        store.skipReview()
                        dismiss()
                    }
                }
            }
        }
        .onAppear {
            qDone = session.qDone
            qUnderstood = session.qUnderstood
            qMore = session.qMoreTime
            reason = session.reason
            note = session.note
        }
    }
}

private struct QuestionRow: View {
    let title: String
    @Binding var value: Int

    var body: some View {
        VStack(alignment: .leading, spacing: 9) {
            Text(title).font(.headline)
            HStack(spacing: 8) {
                answerButton("نعم", code: 1)
                answerButton("لا", code: 2)
            }
        }
    }

    private func answerButton(_ text: String, code: Int) -> some View {
        Button {
            value = value == code ? 0 : code
        } label: {
            Text(text)
                .font(.subheadline.bold())
                .frame(maxWidth: .infinity)
                .padding(11)
                .background(value == code ? IlzamStyle.accent.opacity(0.25) : IlzamStyle.panel,
                            in: RoundedRectangle(cornerRadius: 9))
                .overlay(RoundedRectangle(cornerRadius: 9)
                    .stroke(value == code ? IlzamStyle.accent : Color.clear, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

private struct MetricCard: View {
    let title: String
    let value: String
    let tint: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title).font(.caption).foregroundStyle(IlzamStyle.muted)
            Text(value)
                .font(.headline.monospacedDigit())
                .foregroundStyle(tint)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(IlzamStyle.panel, in: RoundedRectangle(cornerRadius: 12))
    }
}

private extension View {
    func ilzamPanel() -> some View {
        self
            .padding(15)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(IlzamStyle.panel, in: RoundedRectangle(cornerRadius: 16))
    }
}

private func shortDuration(_ value: Int) -> String {
    let hours = value / 60
    let minutes = value % 60
    if hours > 0 && minutes > 0 { return "\(hours)س \(minutes)د" }
    if hours > 0 { return "\(hours) ساعة" }
    return "\(minutes) د"
}

private func clock(_ seconds: TimeInterval) -> String {
    let total = max(0, Int(seconds))
    return String(format: "%02d:%02d:%02d", total / 3600, (total / 60) % 60, total % 60)
}


private func compressedPhotoData(_ data: Data) -> Data {
    guard let image = UIImage(data: data) else { return data }
    let maxDimension: CGFloat = 1440
    let longest = max(image.size.width, image.size.height)
    let scale = min(1, maxDimension / max(1, longest))
    let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
    let renderer = UIGraphicsImageRenderer(size: size)
    return renderer.jpegData(withCompressionQuality: 0.72) { _ in
        image.draw(in: CGRect(origin: .zero, size: size))
    }
}
