# 混淆规则（首版 minify=false，此文件仅预留）
# tyme4j 通过反射较少，主要保留注解与协程
-keepattributes *Annotation*
-keepnames class com.tyme.** { *; }
dontwarn kotlinx.coroutines.**
