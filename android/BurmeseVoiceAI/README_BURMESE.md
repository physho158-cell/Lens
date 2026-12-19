# အသံအကူ — Android app

မင်းပေးထားတဲ့ `BurmeseVoiceAI_Android_Project.zip` ကို အခြေခံပြီး ပြန်လည်စီစဉ်ထားတဲ့ မြန်မာအသံအမိန့် Android app ဖြစ်ပါတယ်။ ဒီ project ကို repository ရဲ့ `android/BurmeseVoiceAI/` ထဲမှာ သီးခြားထားပြီး Lens API ကို မပြောင်းလဲထားပါ။

## လုပ်နိုင်တဲ့အရာများ

- ခလုတ်နှိပ်ပြီး မြန်မာလို အသံအမိန့်ပေးခြင်း (နောက်ကွယ်မှာ အမြဲနားထောင်မနေပါ)
- ဖုန်းထဲရှိ launch လုပ်လို့ရတဲ့ app များကို နာမည်ပြောပြီး ဖွင့်ခြင်း — ဥပမာ Gmail, Drive, Docs, Sheets, Slides, YouTube, Maps
- YouTube နှင့် Maps တွင် ရှာဖွေခြင်း
- Clock app ထဲတွင် alarm သတ်မှတ်ရန်ဖွင့်ခြင်း
- Media volume ပြောင်းခြင်း၊ ဓာတ်မီးဖွင့်/ပိတ်ခြင်း၊ Home/Back လုပ်ခြင်း
- ရိုးရိုး command အချို့ကို ဖုန်းပေါ်မှာပဲ နားလည်ခြင်း။ မသိတဲ့ command ကို Gemini နဲ့ နားလည်စေရန် optional API key ထည့်နိုင်ခြင်း

## ဖုန်းထဲတင်ရန် APK ထုတ်ခြင်း

1. ဒီ branch ရဲ့ ပြောင်းလဲမှုတွေကို GitHub ပေါ် push လုပ်ပါ။ Android source သို့မဟုတ် build workflow ပြောင်းလဲပြီး push လုပ်တိုင်း `Build Burmese Voice AI APK` workflow က APK တည်ဆောက်ပါမယ်။
2. GitHub ရဲ့ **Actions** tab မှာ workflow run အောင်မြင်ပြီးလျှင် `BurmeseVoiceAI-debug-apk` artifact ကို download လုပ်ပါ။
3. ZIP ကိုဖြည်ပြီး `app-debug.apk` ကို Android ဖုန်းထဲထည့်ကာ install လုပ်ပါ။ Android က “Install unknown apps” ခွင့်ပြုချက် မေးနိုင်ပါတယ်။
4. ဒီ APK က debug build ဖြစ်ပါတယ်။ ကိုယ်ပိုင်ဖုန်းမှာ စမ်းသပ်ရန်ဖြစ်ပြီး Play Store တင်ရန် production signing မပါဝင်ပါ။

Android Studio မှာ build လုပ်လိုလျှင် `android/BurmeseVoiceAI/` folder ကို project အဖြစ်ဖွင့်ပြီး Android SDK 34 နှင့် JDK 17 အသုံးပြုပါ။ Command line မှာ Gradle 8.7 ရှိလျှင်:

```bash
gradle --no-daemon -p android/BurmeseVoiceAI :app:assembleDebug
```

APK ကို `android/BurmeseVoiceAI/app/build/outputs/apk/debug/app-debug.apk` မှာ ရပါမယ်။

## ပထမဆုံး အသုံးပြုခြင်း

1. App ထဲက **လိုအပ်တဲ့ Settings ဖွင့်ရန်** ကို တစ်ချက်နှိပ်ပါ။ Android က Microphone နှင့် Camera (ဓာတ်မီးအတွက်သာ) ခွင့်ပြုချက်ကို ကိုယ်တိုင်အတည်ပြုခိုင်းပြီးနောက် Accessibility ဆက်တင်ကို တိုက်ရိုက်ဖွင့်ပေးပါမယ်။ Android လုံခြုံရေးစည်းမျဉ်းအရ ခွင့်ပြုချက်များကို app က သင့်အစား တိတ်တဆိတ်ဖွင့်မပေးနိုင်ပါ — system prompt ကို အတည်ပြုပြီး Accessibility switch ကို ကိုယ်တိုင်ဖွင့်ပါ။
2. အသံမှတ်မိစနစ်ကို Android ရဲ့ speech recognition service က ပံ့ပိုးပေးပါတယ်။ YouTube ဖွင့်ခြင်း၊ Maps ရှာခြင်း၊ အသံ/ဓာတ်မီးပြောင်းခြင်းလို အခြေခံအမိန့်တွေကို API key မထည့်ဘဲ စမ်းနိုင်ပါတယ်။
3. အခြားသဘာဝကျတဲ့ command တွေကို Gemini ဖြင့်နားလည်စေလိုလျှင် ကိုယ့် Google AI Studio API key ကို ထည့်ပါ။ Key ကို ဒီဖုန်းရဲ့ Android Keystore ဖြင့် encrypt လုပ်သိမ်းပြီး၊ app က key ကို မပြသပါ။
4. **Accessibility ဆက်တင်ကို တိုက်ရိုက်ဖွင့်ရန်** ခလုတ်က Android ရဲ့ Accessibility စာမျက်နှာကို ဖွင့်ပေးသည်။ အဲဒီစာမျက်နှာမှာ အသံအကူ service ကို ရွေးပြီး switch ကို ကိုယ်တိုင်ဖွင့်/အတည်ပြုပါ။ App permission များကို ပြန်ပြောင်းရန် **ဒီ app ရဲ့ permission ဆက်တင်ဖွင့်ရန်** ကို သုံးပါ။
5. Alarm, SMS ရေးရန် app ဖွင့်ခြင်းနှင့် ဘဏ် app ဖွင့်ခြင်းလို အရေးကြီးနိုင်သည့်အရာတွေကို အတည်ပြုခိုင်းပါတယ်။ SMS ကို app က အလိုအလျောက် မပို့ပါ — စာသားကို စစ်ပြီး ဖုန်းရဲ့ SMS app ထဲမှာ ကိုယ်တိုင် Send နှိပ်ရပါမယ်။

## ကိုယ်ရေးအချက်အလက်နှင့် ကန့်သတ်ချက်များ

- အခြေခံအမိန့်များကို app က စက်ပေါ်မှာပဲ စစ်ဆေးပါတယ်။ API key သိမ်းထားလျှင် မသိတဲ့ command ရဲ့ အသိအမှတ်ပြုစာသားကိုသာ Google Gemini API သို့ ပို့နိုင်ပါတယ်။ အသံဖမ်းယူ/စာသားပြောင်းလဲခြင်းကို Android ရဲ့ ရွေးချယ်ထားသော speech service က ကိုင်တွယ်နိုင်ပါတယ်။ Password, OTP, PIN နှင့် ဘဏ်အချက်အလက်များကို အသံနဲ့ မပြောပါနှင့်။
- App က အသုံးပြုနေသော session အတွင်း command အကျဉ်းချုပ် ၅ ခုအထိသာ ပြပြီး app ပိတ်လျှင် log ကို မသိမ်းပါ။
- Accessibility service သည် Home/Back အတွက်သာဖြစ်ပြီး အခြား app ၏မျက်နှာပြင်စာသားကို မဖတ်၊ မနှိပ်၊ မသိမ်းပါ။
- Android က app တစ်ခုကို တခြား app အားလုံးကို အကန့်အသတ်မရှိ ထိန်းချုပ်ခွင့်မပေးပါ။ ငွေလွှဲခြင်း၊ ဖျက်ခြင်း၊ ဝယ်ယူခြင်း၊ ဖုန်းခေါ်ခြင်း၊ စကားဝှက်ထည့်ခြင်း၊ arbitrary screen taps နှင့် background wake-word listening ကို ဒီ version က မလုပ်ပါ။
- Gmail/Drive/Docs/Sheets/Slides ကို ဖွင့်နိုင်သော်လည်း ၎င်းတို့၏ email သို့မဟုတ် files ကို ဖတ်/ပြင်ရန် Google OAuth ခွင့်ပြုချက်နှင့် သီးခြား server-side integration လိုအပ်ပါတယ်။ Arena ထဲက connector ခွင့်ပြုချက်တွေကို Android APK ထဲသို့ တိုက်ရိုက်ကူးထည့်လို့မရပါ။ ဒီ app က connector account data ကို မဖတ်ပါ။
- ဒီ project သည် Android အတွက်ဖြစ်ပါတယ်။ iPhone/iOS မှာ အခြား app များကို ဒီလိုထိန်းချုပ်ခြင်းကို iOS က မခွင့်ပြုပါ။
