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

## ပထမဆုံး အသုံးပြုခြင်း — Settings မလိုပါ

1. App ကိုဖွင့်ပြီး အပေါ်က **အသံနဲ့ စတင်ပြောရန်** ကို တစ်ချက်နှိပ်ပါ။ ပထမဆုံးအကြိမ်သာ Android ရဲ့ Microphone ခွင့်ပြုချက်ကို **Allow** လုပ်ပါ။ ခွင့်ပြုပြီးတာနဲ့ အသံနားထောင်မှု အလိုအလျောက် စတင်ပါမယ်။ Settings ထဲကို ကိုယ်တိုင်သွားစရာမလိုပါ။
2. YouTube ဖွင့်ခြင်း၊ Maps ရှာခြင်းလို အခြေခံအမိန့်တွေကို Gemini API key မထည့်ဘဲ သုံးနိုင်ပါတယ်။ App က Android ရဲ့ ရွေးထားတဲ့ **Voice input** engine ကို အသုံးပြုပါတယ် — **Digital assistant app: Google** ဆိုတာနဲ့ မတူပါ။ Engine အမှားပြန်ပေးလျှင် Google voice input ကို အလိုအလျောက် ပြန်စမ်းပါတယ်။ မရသေးလျှင် Settings → **Assist & voice input** → **Voice input** ထဲမှာ Google ကို တစ်ကြိမ်ရွေးပါ (ရှိလျှင်)၊ သို့မဟုတ် လိုအပ်တဲ့ Microphone ခွင့်ပြုချက်ကို Allow လုပ်ပါ။ Android က အခြား app ရဲ့ ခွင့်ပြုချက် သို့မဟုတ် engine ရွေးချယ်မှုကို အလိုအလျောက် မပြောင်းပေးနိုင်ပါ။
3. ဓာတ်မီးအမိန့်ကို ပထမဆုံးသုံးချိန်မှာ Camera ခွင့်ပြုချက်ကိုသာ ထပ်တောင်းပါမယ်။ Home/Back အမိန့်ကို မသုံးလျှင် Accessibility ကို ဖွင့်ရန်မလိုပါ။
4. မသိတဲ့အမိန့်တွေကို Gemini နဲ့ နားလည်စေလိုလျှင် ကိုယ့် Google AI Studio API key ကို ထည့်ပါ။ ဒါလည်း ရွေးချယ်စရာသာဖြစ်ပြီး အခြေခံအသုံးပြုမှုအတွက် မလိုပါ။ Key ကို Android Keystore နဲ့ encrypt လုပ်သိမ်းပါတယ်။
5. ခွင့်ပြုချက်ပြဿနာရှိမှ **App ဆက်တင်** ကိုဖွင့်ပါ။ Home/Back လိုလျှင် **Accessibility** ကိုဖွင့်ပြီး Android စာမျက်နှာမှာ service switch ကို ကိုယ်တိုင်အတည်ပြုပါ။ Android လုံခြုံရေးကြောင့် app က permission ကို သင့်အစား အလိုအလျောက် ဖွင့်ပေးလို့မရပါ။
6. Alarm, SMS ရေးရန် app ဖွင့်ခြင်းနဲ့ ဘဏ် app ဖွင့်ခြင်းလို အရေးကြီးတဲ့အရာတွေကို အတည်ပြုခိုင်းပါတယ်။ SMS ကို အလိုအလျောက် မပို့ပါ — စစ်ဆေးပြီး Send ကို ကိုယ်တိုင်နှိပ်ရပါမယ်။

## ကိုယ်ရေးအချက်အလက်နှင့် ကန့်သတ်ချက်များ

- အခြေခံအမိန့်များကို app က စက်ပေါ်မှာပဲ စစ်ဆေးပါတယ်။ API key သိမ်းထားလျှင် မသိတဲ့ command ရဲ့ အသိအမှတ်ပြုစာသားကိုသာ Google Gemini API သို့ ပို့နိုင်ပါတယ်။ အသံဖမ်းယူ/စာသားပြောင်းလဲခြင်းကို Android ရဲ့ လက်ရှိရွေးထားသော Voice input service သို့မဟုတ် အမှားဖြစ်ချိန် Google voice input fallback က ကိုင်တွယ်နိုင်ပါတယ်။ Password, OTP, PIN နှင့် ဘဏ်အချက်အလက်များကို အသံနဲ့ မပြောပါနှင့်။
- App က အသုံးပြုနေသော session အတွင်း command အကျဉ်းချုပ် ၅ ခုအထိသာ ပြပြီး app ပိတ်လျှင် log ကို မသိမ်းပါ။
- Accessibility service သည် Home/Back အတွက်သာဖြစ်ပြီး အခြား app ၏မျက်နှာပြင်စာသားကို မဖတ်၊ မနှိပ်၊ မသိမ်းပါ။
- Android က app တစ်ခုကို တခြား app အားလုံးကို အကန့်အသတ်မရှိ ထိန်းချုပ်ခွင့်မပေးပါ။ ငွေလွှဲခြင်း၊ ဖျက်ခြင်း၊ ဝယ်ယူခြင်း၊ ဖုန်းခေါ်ခြင်း၊ စကားဝှက်ထည့်ခြင်း၊ arbitrary screen taps နှင့် background wake-word listening ကို ဒီ version က မလုပ်ပါ။
- Gmail/Drive/Docs/Sheets/Slides ကို ဖွင့်နိုင်သော်လည်း ၎င်းတို့၏ email သို့မဟုတ် files ကို ဖတ်/ပြင်ရန် Google OAuth ခွင့်ပြုချက်နှင့် သီးခြား server-side integration လိုအပ်ပါတယ်။ Arena ထဲက connector ခွင့်ပြုချက်တွေကို Android APK ထဲသို့ တိုက်ရိုက်ကူးထည့်လို့မရပါ။ ဒီ app က connector account data ကို မဖတ်ပါ။
- ဒီ project သည် Android အတွက်ဖြစ်ပါတယ်။ iPhone/iOS မှာ အခြား app များကို ဒီလိုထိန်းချုပ်ခြင်းကို iOS က မခွင့်ပြုပါ။
