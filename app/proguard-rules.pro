-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.geckoview.**
-keep class com.example.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public <init>();
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn java.beans.**
-dontwarn org.yaml.snakeyaml.**
