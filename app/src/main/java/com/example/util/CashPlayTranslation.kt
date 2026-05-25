package com.example.util

object CashPlayTranslation {

    enum class Language {
        ENGLISH, URDU
    }

    private val en = mapOf(
        "app_name" to "CashPlay PK",
        "tagline" to "Play, Earn, and Withdraw to JazzCash & EasyPaisa",
        "pkr" to "PKR",
        "balance" to "Active Balance",
        "pending" to "Pending",
        "approved" to "Approved",
        "rejected" to "Rejected",
        "withdraw_now" to "Withdraw Now",
        "min_withdraw" to "Min Withdrawal: 10 PKR",
        "referral_code" to "Your Invite Code",
        "referred_by" to "Referred By",
        "streak" to "Daily Streak",
        "streak_day" to "Day %d",
        "claim_daily" to "Claim Daily Reward",
        "watch_ads" to "Watch Video Ads",
        "lucky_spin" to "Lucky Spin Wheel",
        "scratch_win" to "Scratch & Win",
        "mini_games" to "Earning Mini Games",
        "tasks_board" to "High-Paying Tasks",
        "leaderboard" to "Top Earners PK",
        "invite_earn" to "Referral Program",
        "admin_portal" to "Admin Control API",
        "phone_label" to "Phone Number (03xxxxxxxxx)",
        "email_label" to "Gmail Address",
        "name_label" to "Full Name",
        "otp_label" to "Enter 4-Digit OTP",
        "enter_ref" to "Referral Code (Optional)",
        "login_title" to "Secure Authentication",
        "payout_history" to "Payout Request Log",
        "anticheat_active" to "Anti-Fraud AI Shield Enabled",
        "vpn_restrict" to "VPN Connection Detected! Please disconnect VPN to access earning features.",
        "emulator_restrict" to "Security Alert: Virtual devices (Emulators) & root access are prohibited under Play regulations.",
        "ban_alert" to "Your account is flagged & restricted by Admin Review.",
        "submit_withdrawal" to "Request PKR Payout",
        "account_no" to "Wallet Telephone No",
        "account_title" to "Account Holder Title",
        "withdraw_success" to "Payout request submitted!",
        "withdrawing" to "Processing transaction...",
        "claim" to "Get Reward",
        "verify_task" to "Verify Task Completion",
        "task_timer" to "Verifying task in %ds...",
        "spin_limit" to "Spins left today: %d",
        "ad_limit" to "Ads left today: %d",
        "scratch_limit" to "Scratch cards left: %d",
        "tap_game" to "Coin Tap Rush",
        "predict_game" to "Forex Trend Predictor",
        "play_now" to "Play & Earn",
        "leader" to "Rank",
        "invite_input_hint" to "Enter friend's phone number",
        "btn_invite" to "Claim 1,000 PKR Bonus",
        "admin_pin_prompt" to "Enter Secure Admin PIN"
    )

    private val ur = mapOf(
        "app_name" to "کیش پلے PK",
        "tagline" to "کھیلیں، کمائیں اور جاز کیش اور ایزی پیسہ نکالیں",
        "pkr" to "روپے",
        "balance" to "موجودہ بیلنس",
        "pending" to "انتظار",
        "approved" to "منظور شدہ",
        "rejected" to "مسترد شدہ",
        "withdraw_now" to "رقم نکلوائیں",
        "min_withdraw" to "کم از کم ادائیگی: 10 روپے",
        "referral_code" to "آپ کا ریفرل کوڈ",
        "referred_by" to "ریفرل بذریعہ",
        "streak" to "روزانہ کا انعام",
        "streak_day" to "دن %d",
        "claim_daily" to "انعام حاصل کریں",
        "watch_ads" to "ویڈیو اشتہارات دیکھ کر کمائیں",
        "lucky_spin" to "لکی اسپن وہیل",
        "scratch_win" to "اسکریچ کارڈز",
        "mini_games" to "آمدنی کے منی گیمز",
        "tasks_board" to "کیش ٹاسک بورڈ",
        "leaderboard" to "سب سے زیادہ کمانے والے",
        "invite_earn" to "دوستوں کو مدعو کریں",
        "admin_portal" to "ایڈمن پینل",
        "phone_label" to "فون نمبر (03xxxxxxxxx)",
        "email_label" to "جی میل ایڈریس",
        "name_label" to "پورا نام",
        "otp_label" to "4 ہندسوں والا OTP درج کریں",
        "enter_ref" to "ریفرل کوڈ (اختیاری)",
        "login_title" to "محفوظ لاگ ان/سائن اپ",
        "payout_history" to "ادائیگی کی تاریخ",
        "anticheat_active" to "اینٹی چیٹ شیلڈ آن ہے",
        "vpn_restrict" to "وی پی این چالو ہے! کمانے کے لیے وی پی این بند کریں۔",
        "emulator_restrict" to "سیکیورٹی الرٹ: ایمولیٹر اور روٹ شدہ ڈیوائسز ممنوع ہیں۔",
        "ban_alert" to "آپ کا اکاؤنٹ ایڈمن پینل کی طرف سے بلاک کر دیا گیا ہے۔",
        "submit_withdrawal" to "رقم نکالنے کی درخواست",
        "account_no" to "والٹ موبائل نمبر",
        "account_title" to "اکاؤنٹ ہولڈر کا نام",
        "withdraw_success" to "درخواست کامیابی سے جمع ہوگئی ہے!",
        "withdrawing" to "ادائیگی کی کارروائی جاری ہے...",
        "claim" to "انعام لیں",
        "verify_task" to "ٹاسک کی تصدیق کریں",
        "task_timer" to "تصدیق ہو رہی ہے: %d سیکنڈ...",
        "spin_limit" to "آج کے اسپن باقی ہیں: %d",
        "ad_limit" to "آج کے اشتہار باقی ہیں: %d",
        "scratch_limit" to "باقی اسکریچ کارڈز: %d",
        "tap_game" to "کوائن ٹیپ رش",
        "predict_game" to "فاریکس ٹرینڈ پیشگوئی",
        "play_now" to "کھیلیں اور کمائیں",
        "leader" to "درجہ",
        "invite_input_hint" to "دوست کا فون نمبر لکھیں",
        "btn_invite" to "1000 روپے بونس حاصل کریں",
        "admin_pin_prompt" to "ایڈمن کا خفیہ پن درج کریں"
    )

    fun getString(key: String, lang: Language): String {
        return if (lang == Language.URDU) {
            ur[key] ?: en[key] ?: key
        } else {
            en[key] ?: key
        }
    }
}
