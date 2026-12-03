# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Preserve reflection-invoked Bluetooth packet methods in release R8 builds
-keepclassmembers class com.messenger.prime.BluetoothConnectionManager$ConnectedThread {
    public void sendPacket(byte, byte[]);
    public void streamFilePacket(byte, byte[], java.io.File);
}
-keepclassmembers class com.messenger.prime.PrimeBluetoothService$** {
    public void sendPacket(byte, byte[]);
    public void streamFilePacket(byte, byte[], java.io.File);
}

# Preserve Gson-serialized models
-keep class com.messenger.prime.emoji.StickerPack { *; }

# Preserve WebView JavascriptInterface methods
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Preserve Plugin SDK / LuaJ / BeanShell / DEX plugin bridges
-keep class com.messenger.prime.PrimePluginBridge { *; }
-keep class com.messenger.prime.AndroidPluginBridge { *; }
-keep class com.messenger.prime.PluginItem { *; }
-keep class com.messenger.prime.PluginEventContext { *; }
-keep class com.messenger.prime.PluginExecutionResult { *; }
-dontwarn org.luaj.**
-dontwarn bsh.**
-keep class org.luaj.** { *; }
-keep class bsh.** { *; }
