# The phone app's engine finds much of itself by name (JSON by annotations, fields set by reflection): kept whole
-keep class com.liskovsoft.** { *; }
-keep class com.google.android.exoplayer2.** { *; }
-keep class androidx.leanback.** { *; }
-keep class androidx.fragment.** { *; }
-keep class androidx.preference.** { *; }
-keep class com.stfalcon.chatkit.** { *; }
-keep class com.eclipsesource.v8.** { *; }
-keep class com.jayway.jsonpath.** { *; }
-keep class net.minidev.** { *; }
-keep class org.chromium.** { *; }
# (its requests are read off generic signatures, its JSON and protocol messages off fields)
-keep class retrofit2.** { *; }
-keep class com.google.gson.** { *; }
-keep class com.google.protobuf.** { *; }
-keep class org.xbill.DNS.** { *; }
-keep class androidx.transition.FragmentTransitionSupport { *; }
-keepclassmembers class androidx.appcompat.widget.Toolbar { <fields>; }
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod,Exceptions
# (JsonPath's other JSON libraries, its log's backend and desktop Java's DNS, which are not here)
-dontwarn com.fasterxml.jackson.**
-dontwarn org.apache.tapestry5.json.**
-dontwarn org.codehaus.jettison.json.**
-dontwarn org.slf4j.impl.**
-dontwarn sun.net.spi.nameservice.**
# (desktop Windows' DNS, JsonPath's Jakarta JSON, Cronet's own build: not here either)
-dontwarn com.sun.jna.**
-dontwarn jakarta.json.**
-dontwarn internal.org.chromium.**
-dontwarn org.chromium.**
-dontwarn javax.naming.**
-dontwarn lombok.**
-dontwarn tools.jackson.**
