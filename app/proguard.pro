# biblioteka siega do tych klas z kodu natywnego
-keep class com.k2fsa.sherpa.onnx.** { *; }
# PDFBox: nieuzywane dodatki (szyfrowane pliki, obrazy JPEG 2000)
-dontwarn org.bouncycastle.**
-dontwarn com.gemalto.jp2.**
