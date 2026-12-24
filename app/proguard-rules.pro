# Giữ model Firestore khi bật rút gọn mã
-keepclassmembers class vn.nguyenbao.bakery.data.firebase.dto.** { *; }

# WebView xem mô hình 3D: giữ các hàm JavaScript gọi vào
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
# Dòng số trong báo lỗi để dễ tra (stack trace)
-keepattributes SourceFile,LineNumberTable
# WorkManager tạo worker bằng tên lớp
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
