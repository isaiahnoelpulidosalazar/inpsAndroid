# Keep rules for the :app demo module with R8 minification enabled.
# Library rules are automatically merged from :inpsAndroid/consumer-rules.pro.

-keep class com.aistudio.inpsandroid.demo.DocCardView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

-keepclassmembers class com.aistudio.inpsandroid.demo.NotesViewModel {
    public <init>(android.app.Application);
}
