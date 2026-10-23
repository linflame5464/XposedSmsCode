-keepclasseswithmembers class * implements de.robv.android.xposed.IXposedHookLoadPackage {
    public void handleLoadPackage(...);
}

-keepclasseswithmembers class * implements de.robv.android.xposed.IXposedHookZygoteInit {
    public void initZygote(...);
}

-keep class com.linflame.xposedsmscode.common.utils.ModuleUtils { *; }

# ==========================
# Release 稳定性
# 旧版构建使用 proguard-android.txt（自带 -dontoptimize），升级 AGP 9 后只能使用
# proguard-android-optimize.txt，优化级别一变就容易破坏依赖反射/类名的代码，
# 这里显式关闭优化，与旧版 Release 行为保持一致。
-dontoptimize

# Fragment / Preference 会由系统按“类名 + 无参构造”重建（屏幕旋转、进程恢复、
# XML 里声明的 Preference），混淆后按名字找不到就会直接崩溃，因此保留类名。
-keepnames class * extends androidx.fragment.app.Fragment

# 数据库实体同时被 greenDAO 与 Gson（备份/记录文件）使用
-keep class com.linflame.xposedsmscode.data.db.entity.** { *; }

# ==========================
# Retrofit / RxJava2：运行时依赖泛型签名、注解和反射构造 Observable<T>
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault
-keep,allowobfuscation interface com.linflame.xposedsmscode.data.http.service.GitlabService { *; }
-keep class com.linflame.xposedsmscode.data.http.entity.** { *; }
-keep,allowobfuscation,allowshrinking class io.reactivex.Observable
-keep,allowobfuscation,allowshrinking class io.reactivex.Flowable
-keep,allowobfuscation,allowshrinking class io.reactivex.Single
-keep,allowobfuscation,allowshrinking class io.reactivex.Maybe
-keep,allowobfuscation,allowshrinking class io.reactivex.Completable

# ==========================
# LibXposed API 102 rules
-dontwarn io.github.libxposed.annotation.**
-adaptresourcefilecontents META-INF/xposed/java_init.list
-keep,allowoptimization,allowobfuscation public class * extends io.github.libxposed.api.XposedModule { public <init>(); }
-keep class com.linflame.xposedsmscode.xp.ModernHookEntry { *; }
-keep class com.linflame.xposedsmscode.xp.HookEntry { *; }


# ==========================
# Umeng analyze proguard start

#-keepclassmembers class * {
#   public <init> (org.json.JSONObject);
#}
#
#-keep public class com.linflame.xposedsmscode.R$*{
#public static final int *;
#}
#
#-keepclassmembers enum * {
#    public static **[] values();
#    public static ** valueOf(java.lang.String);
#}
#
#-keep class com.umeng.** {*;}

# Umeng analyze proguard end
# ==========================


# ==========================

# ==========================


# ==========================
# greenDAO 3 proguard start
### greenDAO 3
### GreenDaoUpgradeHelper
-keepclassmembers class * extends org.greenrobot.greendao.AbstractDao {
    public static java.lang.String TABLENAME;
    public static void dropTable(org.greenrobot.greendao.database.Database, boolean);
    public static void createTable(org.greenrobot.greendao.database.Database, boolean);
}
-keep class **$Properties {*;}

# If you do not use SQLCipher:
-dontwarn org.greenrobot.greendao.database.**
# If you do not use RxJava:
-dontwarn rx.**

# greenDAO 3 proguard end
# ==========================


# ==========================
# bugly proguard start

#-dontwarn com.tencent.bugly.**
#-keep public class com.tencent.bugly.** {
#    *;
#}

# bugly proguard end
# ==========================


# ==========================
# okhttp3 start
# okhttp3 会按需探测下面这些可选的 TLS 实现，运行库并不打包它们，
# 新版 R8 默认把“缺失的类”当作错误，因此这里显式忽略。
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
# okhttp3 end
# ==========================


# ==========================
# okio start
# okio end
# ==========================