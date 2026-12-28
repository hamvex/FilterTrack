# FilterTrack v1.3.0

<div dir="rtl">

## تغییرات این نسخه

- کرهٔ صفحهٔ خانه فقط وقتی روشن می‌شود که هر سه سایت و دست‌کم یک سایت مرجع روی نسخهٔ IP انتخابی پاسخ موفق بدهند.
- با تغییر اتصال، نتیجهٔ قبلی در تاریخچه می‌ماند و کره تا تست بعدی خاکستری می‌شود.
- بعد از تغییر دستی اتصال، می‌توان تست بعدی را به برنامه سپرد. با اولین موفقیت کامل، تکرار متوقف می‌شود و اتصال حفظ می‌شود.
- حالت پرواز خودکار با Shizuku اضافه شد. این قابلیت آزمایشی است، به دسترسی ویژه و مجوز تلفن نیاز دارد و حداکثر ۱۰ بار تلاش می‌کند. ممکن است تماس یا پیامک را از دست بدهید. عملکرد آن روی گوشی واقعی هنوز تأیید نشده است.

## نصب روی اندروید ۱۰ و بالاتر

فایل **FilterTrack-1.3.0.apk** را از بخش Assets دریافت کنید. اگر دریافت APK مستقیم ممکن نبود، فایل **FilterTrack-Install-1.3.0.zip** را باز کنید و APK داخل آن را نصب کنید. فایل‌های Source code برای توسعه‌دهندگان هستند.

نسخهٔ ۱.۳.۰ با همان گواهی آزمایشی نسخهٔ ۱.۲.۰ امضا شده است. برای به‌روزرسانی برنامه را حذف نکنید. برای تست عادی به Shizuku نیاز ندارید.

</div>

## Verification

The standalone SDK build passed 66 local checks including 12 loopback HTTPS probes and seven simulated radio scenarios. Automatic airplane mode still needs physical-device testing. The release is signed with the existing **NetLens Test Build** certificate.

**APK SHA-256**

```text
5aad2b4941e0554de3f8e069abdc77970fc3c6bac404d7c237249f72bcd248a6
```

**Signing certificate SHA-256**

```text
d2c36117f39a316f205e530eb912b1c14ab9132a1c6575bfdf52dcd6c744e867
```
