# Sajim's Assistant — Android project (phone workflow)

এই ZIP-টি Android source project; এটি এখনো APK নয়।

## বর্তমান starter build-এ
- Navy/black এবং blue-violet gradient UI, animated orb
- বাংলা প্রধান UI; ইংরেজি নির্দেশের কিছু keyword বোঝে
- Android speech recognition input এবং Text-to-Speech reply
- typed/voice command—দুটোর আগেই confirmation dialog
- YouTube, Facebook, Messenger, WhatsApp খুলতে পারে (ইনস্টল থাকলে)
- Alarm screen, Wi-Fi settings, general Settings খুলতে পারে
- Home-screen widget source

## এখনো অসম্পূর্ণ
- Hybrid AI provider/backend সংযোগ
- Local LLM model
- Accessibility দিয়ে অন্য অ্যাপের ভিতরে multi-step automation
- Facebook/Messenger/WhatsApp-এ স্বয়ংক্রিয় send/post
- contact picker/call confirmation
- file manager ও safe delete review
- বাস্তব Vivo Y20-তে install/device test

## ফোন দিয়ে APK build
1. ZIP extract করে GitHub-এ নতুন repository তৈরি করে সব ফাইল upload করো (hidden `.github` folder-সহ)।
2. Repository-র Actions tab খোলো।
3. "Build Sajim Assistant APK" workflow নির্বাচন করে Run workflow চাপো।
4. সফল run খুলে Artifacts থেকে `sajims-assistant-debug-apk` download করো।
5. ZIP extract করে `app-debug.apk` ইনস্টল করো।

## Hybrid AI কেন এখনো অনুপস্থিত
Hybrid AI-তে offline command parser + online AI backend লাগে। Provider-এর secret key APK-তে রাখা নিরাপদ নয়; আলাদা secure backend ও provider configuration প্রয়োজন। কোনো API key এখানে hardcode করা হয়নি।
