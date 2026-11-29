# إلزام iOS — بداية النقل الأصلي

هذا الفرع مستقل عن Android: `ios-port`. لا تغيّر ملفات Android أو إصداراته أو فروعه.

## الهدف
نقل تجربة إلزام إلى تطبيق iOS أصلي بـ SwiftUI، مع الاحتفاظ بمنطق الجلسات والمواد والدروس والدين والنقاط والرتب والتحديات والإثباتات والمراجعة والإحصائيات والنسخ الاحتياطي.

## الوضع الحالي
هذه أول مرحلة تأسيسية وليست نسخة مكتملة:
- تطبيق SwiftUI قابل للبناء عبر XcodeGen.
- نواة بيانات محلية قابلة للاختبار: المواد، الجلسات، الدين، النقاط، الرتب، وسجل الجلسات.
- مؤقت يعتمد على ساعة monotonic أثناء التشغيل، مع حفظ وقت بدء/انتهاء قابل للاستعادة.
- اختبارات منطقية أساسية.
- لا يوجد حتى الآن حجب Screen Time أو نقل كل شاشات Android.

## فروقات iOS التي لا يجوز إخفاؤها
- لا يوجد بديل عام لـ Android AccessibilityService لمراقبة كل التطبيقات فورياً.
- الحجب يعتمد على FamilyControls وManagedSettings وDeviceActivity، ويتطلب entitlement وموافقة/اختيار المستخدم، وقد لا يتاح كل ذلك على حساب Apple مجاني.
- iOS لا يسمح بمنع المستخدم من Force Quit أو فرض قفل نظامي مطلق.
- لا يمكن اختبار تكامل Screen Time النهائي في Simulator وحده؛ يلزم جهاز حقيقي وصلاحيات فعلية.
- توقيع حساب Apple المجاني له قيود وتجديد دوري، وليس نشر App Store.

## البناء
يتطلب macOS مع Xcode وXcodeGen:
```sh
brew install xcodegen
xcodegen generate --spec project.yml
xcodebuild -project IlzamIOS.xcodeproj -scheme IlzamIOS -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

## ضمانات
- لا توجد أي تغييرات على نسخة Android أو إصدار v1.0.0.
- لا تضع أسرار Apple أو شهادات التوقيع أو ملفات provisioning في Git.
- لا تدّعِ أن ميزة iOS اكتملت قبل تنفيذها واختبارها على جهاز متوافق.
