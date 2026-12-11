# -*- coding: utf-8 -*-
"""向全部语言目录的 strings.xml 批量注入隐私弹窗词条（幂等，重复运行会跳过）。"""
import os, io

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res")

# 每种语言的 5 条翻译：title / body / link / agree / disagree
T = {
    "values": (
        "Privacy Policy",
        "QCall is a local demo tool: simulated calls and SMS are shown on this device only, and all data stays on your phone with nothing uploaded. By tapping Agree, you confirm that you have read and accept the privacy policy.",
        "View full privacy policy",
        "Agree and continue",
        "Decline and exit"),
    "values-zh-rCN": (
        "隐私政策提示",
        "QCall 是本地演示工具：模拟来电与短信仅在本机呈现，所有数据仅保存在您的手机上，不会上传。点击「同意并继续」即表示您已阅读并接受隐私政策。",
        "查看完整隐私政策",
        "同意并继续",
        "不同意并退出"),
    "values-zh-rTW": None,  # 若不存在自动跳过
    "values-ja-rJP": (
        "プライバシーポリシー",
        "QCall はローカル動作のデモツールです。模擬着信と SMS は端末上に表示されるだけで、データは端末内に保存され、アップロードは一切行いません。「同意して続行」をタップすると、プライバシーポリシーを読み同意したものとみなされます。",
        "プライバシーポリシー全文を見る",
        "同意して続行",
        "同意せず終了"),
    "values-ko-rKR": (
        "개인정보 처리방침",
        "QCall은 로컬 데모 도구입니다. 모의 전화와 문자는 이 기기에만 표시되며 모든 데이터는 휴대전화에만 저장되고 업로드되지 않습니다. 동의하고 계속하기를 누르면 개인정보 처리방침을 읽고 동의한 것으로 간주됩니다.",
        "전체 개인정보 처리방침 보기",
        "동의하고 계속하기",
        "동의하지 않고 종료"),
    "values-ru-rRU": (
        "Политика конфиденциальности",
        "QCall — локальный демонстрационный инструмент: имитация звонков и SMS отображается только на этом устройстве, все данные остаются на телефоне и никуда не передаются. Нажимая «Принять», вы подтверждаете, что прочитали и принимаете политику конфиденциальности.",
        "Открыть полную политику",
        "Принять и продолжить",
        "Отклонить и выйти"),
    "values-de-rAT": (
        "Datenschutzhinweis",
        "QCall ist ein lokales Demo-Tool: simulierte Anrufe und SMS werden nur auf diesem Gerät angezeigt, alle Daten bleiben auf dem Telefon und werden nicht hochgeladen. Mit „Zustimmen“ bestätigen Sie, die Datenschutzerklärung gelesen und akzeptiert zu haben.",
        "Vollständige Datenschutzerklärung ansehen",
        "Zustimmen und fortfahren",
        "Ablehnen und beenden"),
    "values-de-rDE": None,
    "values-fr-rFR": (
        "Confidentialité",
        "QCall est un outil de démonstration local : les appels et SMS simulés s\u2019affichent uniquement sur cet appareil, toutes les données restent sur votre téléphone et rien n\u2019est téléversé. En touchant Accepter, vous confirmez avoir lu et accepté la politique de confidentialité.",
        "Voir la politique complète",
        "Accepter et continuer",
        "Refuser et quitter"),
    "values-es-rES": (
        "Aviso de privacidad",
        "QCall es una herramienta de demostración local: las llamadas y SMS simulados se muestran solo en este dispositivo y todos los datos permanecen en el teléfono sin cargarse. Al tocar Aceptar, confirmas que has leído y aceptas la política de privacidad.",
        "Ver la política completa",
        "Aceptar y continuar",
        "Rechazar y salir"),
    "values-it-rIT": (
        "Informativa sulla privacy",
        "QCall è uno strumento dimostrativo locale: chiamate e SMS simulati vengono mostrati solo su questo dispositivo e tutti i dati restano sul telefono senza alcun caricamento. Toccando Accetti, confermi di aver letto e accettato l\u2019informativa sulla privacy.",
        "Vedi l\u2019informativa completa",
        "Accetta e continua",
        "Rifiuta ed esci"),
    "values-pt-rBR": (
        "Aviso de privacidade",
        "O QCall é uma ferramenta de demonstração local: chamadas e SMS simulados são exibidos apenas neste aparelho e todos os dados ficam somente no telefone, sem envio. Ao tocar em Concordar, você confirma que leu e aceita a política de privacidade.",
        "Ver a política completa",
        "Concordar e continuar",
        "Recusar e sair"),
    "values-pt-rPT": (
        "Aviso de privacidade",
        "O QCall é uma ferramenta de demonstração local: chamadas e SMS simulados são apresentados apenas neste dispositivo e todos os dados permanecem no telefone, sem envio. Ao tocar em Concordar, confirma que leu e aceita a política de privacidade.",
        "Ver a política completa",
        "Concordar e continuar",
        "Recusar e sair"),
    "values-ar-rSA": (
        "إشعار الخصوصية",
        "QCall أداة عرض محلية: المكالمات والرسائل المحاكاة تظهر على هذا الجهاز فقط، وتُحفظ جميع البيانات على هاتفك ولا يتم رفعها. بالضغط على موافقة، تأكيد أنك قرأت سياسة الخصوصية وقبلتها.",
        "عرض سياسة الخصوصية الكاملة",
        "موافقة ومتابعة",
        "رفض والخروج"),
    "values-hi-rIN": (
        "गोपनीयता सूचना",
        "QCall एक स्थानीय डेमो उपकरण है: नकली कॉल और SMS केवल इस डिवाइस पर दिखाए जाते हैं और सारा डेटा आपके फ़ोन पर ही रहता है, कुछ भी अपलोड नहीं होता। सहमत हैं दबाकर आप पुष्टि करते हैं कि आपने गोपनीयता नीति पढ़ ली है और स्वीकार करते हैं।",
        "पूरी गोपनीयता नीति देखें",
        "सहमत हों और जारी रखें",
        "अस्वीकार करें और बाहर निकलें"),
    "values-tr-rTR": (
        "Gizlilik Bildirimi",
        "QCall yerel bir demo aracıdır: simüle edilen aramalar ve SMS yalnızca bu cihazda gösterilir, tüm veriler telefonunuzda kalır, hiçbir şey yüklenmez. Onayla\u2019ya dokunarak gizlilik politikasını okuduğunuzu ve kabul ettiğinizi onaylarsınız.",
        "Tam gizlilik politikasını gör",
        "Onayla ve devam et",
        "Reddet ve çık"),
    "values-nl-rNL": (
        "Privacyvermelding",
        "QCall is een lokale demotool: gesimuleerde oproepen en sms\u2019jes worden alleen op dit apparaat getoond en alle gegevens blijven op uw telefoon, er wordt niets geüpload. Door op Akkoord te tikken bevestigt u dat u het privacybeleid hebt gelezen en geaccepteerd.",
        "Volledig privacybeleid bekijken",
        "Akkoord en doorgaan",
        "Weigeren en afsluiten"),
    "values-pl-rPL": (
        "Prywatność",
        "QCall to lokalne narzędzie demonstracyjne: symulowane połączenia i SMS-y są wyświetlane tylko na tym urządzeniu, a wszystkie dane pozostają na telefonie — nic nie jest wysyłane. Dotykając Akceptuj, potwierdzasz, że przeczytałeś i akceptujesz politykę prywatności.",
        "Zobacz pełną politykę",
        "Akceptuj i kontynuuj",
        "Odrzuć i zakończ"),
    "values-sv-rSE": (
        "Integritetspolicy",
        "QCall är ett lokalt demoverktyg: simulerade samtal och SMS visas endast på den här enheten och all data stannar på telefonen — inget laddas upp. Genom att trycka Godkänn bekräftar du att du läst och accepterat integritetspolicyn.",
        "Visa fullständig policy",
        "Godkänn och fortsätt",
        "Avböj och avsluta"),
    "values-da-rDK": (
        "Privatlivspolitik",
        "QCall er et lokalt demoværktøj: simulerede opkald og sms\u2019er vises kun på denne enhed, og alle data forbliver på telefonen — intet uploades. Ved at trykke Acceptér bekræfter du, at du har læst og accepteret privatlivspolitikken.",
        "Se fuld privatlivspolitik",
        "Acceptér og fortsæt",
        "Afvis og afslut"),
    "values-fi-rFI": (
        "Tietosuojailmoitus",
        "QCall on paikallinen demotyökalu: simuloidut puhelut ja tekstiviestit näkyvät vain tällä laitteella ja kaikki tiedot jäävät puhelimeen — mitään ei lähetetä. Hyväksy-napauttamalla vahvistat lukeneesi ja hyväksyneesi tietosuojakäytännön.",
        "Näytä koko tietosuojakäytäntö",
        "Hyväksy ja jatka",
        "Hylkää ja poistu"),
    "values-no-rNO": (
        "Personvern",
        "QCall er et lokalt demoverktøy: simulerte anrop og SMS vises bare på denne enheten, og alle data forblir på telefonen — ingenting lastes opp. Ved å trykke Godta bekrefter du at du har lest og godtar personvernpolicyen.",
        "Se hele personvernpolicyen",
        "Godta og fortsett",
        "Avslå og avslutt"),
    "values-el-rGR": (
        "Απόρρητο",
        "Το QCall είναι τοπικό εργαλείο επίδειξης: προσομοιωμένες κλήσεις και SMS εμφανίζονται μόνο σε αυτή τη συσκευή και όλα τα δεδομένα παραμένουν στο τηλέφωνο — δεν γίνεται καμία αποστολή. Πατώντας Αποδοχή, επιβεβαιώνετε ότι διαβάσατε και αποδέχεστε την πολιτική απορρήτου.",
        "Προβολή πλήρους πολιτικής",
        "Αποδοχή και συνέχεια",
        "Απόρριψη και έξοδος"),
    "values-cs-rCZ": (
        "Zásady soukromí",
        "QCall je místní demo nástroj: simulované hovory a SMS se zobrazují pouze v tomto zařízení a všechna data zůstávají v telefonu — nic se neodesílá. Klepnutím na Souhlasím potvrzujete, že jste si zásady soukromí přečetli a přijali je.",
        "Zobrazit celé zásady",
        "Souhlasím a pokračovat",
        "Odmítnout a ukončit"),
    "values-hu-rHU": (
        "Adatvédelmi nyilatkozat",
        "A QCall helyi demóeszköz: a szimulált hívások és SMS-ek csak ezen a készüléken jelennek meg, minden adat a telefonon marad — semmi nem töltődik fel. Az Elfogadom megérintésével megerősíti, hogy elolvasta és elfogadja az adatvédelmi nyilatkozatot.",
        "Teljes nyilatkozat megtekintése",
        "Elfogadom és folytatom",
        "Elutasítás és kilépés"),
    "values-ro-rRO": (
        "Confidențialitate",
        "QCall este o unealtă demonstrativă locală: apelurile și SMS-urile simulate se afișează doar pe acest dispozitiv, iar toate datele rămân pe telefon — nimic nu se încarcă. Atingând Accept, confirmați că ați citit și acceptați politica de confidențialitate.",
        "Vezi politica completă",
        "Accept și continui",
        "Refuz și ies"),
    "values-uk-rUA": (
        "Політика конфіденційності",
        "QCall — локальний демонстраційний інструмент: імітовані дзвінки та SMS відображаються лише на цьому пристрої, усі дані залишаються на телефоні й нікуди не надсилаються. Натискаючи «Прийняти», ви підтверджуєте, що прочитали політику конфіденційності та приймаєте її.",
        "Переглянути повну політику",
        "Прийняти й продовжити",
        "Відхилити й вийти"),
    "values-in": (
        "Pemberitahuan privasi",
        "QCall adalah alat demo lokal: panggilan dan SMS simulasi hanya ditampilkan di perangkat ini dan semua data tetap di ponsel Anda — tidak ada yang diunggah. Dengan mengetuk Setuju, Anda mengonfirmasi bahwa Anda telah membaca dan menerima kebijakan privasi.",
        "Lihat kebijakan lengkap",
        "Setuju dan lanjutkan",
        "Tolak dan keluar"),
    "values-vi-rVN": (
        "Quyền riêng tư",
        "QCall là công cụ trình diễn cục bộ: cuộc gọi và SMS mô phỏng chỉ hiển thị trên thiết bị này và toàn bộ dữ liệu nằm trên điện thoại của bạn — không tải lên anything. Chạm Đồng nghĩa, bạn xác nhận đã đọc và chấp nhận chính sách quyền riêng tư.",
        "Xem chính sách đầy đủ",
        "Đồng ý và tiếp tục",
        "Từ chối và thoát"),
    "values-af-rZA": (
        "Privaatheidskennisgewing",
        "QCall is \u2019n plaaslike demogereedskap: gesimuleerde oproepe en SMS\u2019e word slegs op hierdie toestel gewys en alle data bly op u telefoon — niks word opgelaai nie. Deur Stem toe te raak, bevestig u dat u die privaatheidsbeleid gelees en aanvaar het.",
        "Bekyk volle privaatheidsbeleid",
        "Stem toe en gaan voort",
        "Weier en sluit af"),
    "values-ca-rES": (
        "Avís de privacitat",
        "QCall és una eina de demostració local: les trucades i SMS simulats es mostren només en aquest dispositiu i totes les dades es queden al telèfon, sense pujar res. En tocar Acceptar, confirmeu que heu llegit i accepteu la política de privacitat.",
        "Veure la política completa",
        "Acceptar i continuar",
        "Rebutjar i sortir"),
    "values-iw-rIL": (
        "הודעת פרטיות",
        "QCall הוא כלי הדגמה מקומי: שיחות ו-SMS מדומים מוצגים במכשיר זה בלבד, וכל הנתונים נשארים בטלפון שלכם — שום דבר לא מועלה. בהקשה על אישור, אתם מאשרים שקראתם ומקבלים את מדיניות הפרטיות.",
        "הצגת מדיניות מלאה",
        "אישור והמשך",
        "דחייה ויציאה"),
    "values-kk-rKZ": (
        "Құпиялық ескертпесі",
        "QCall — жергілікті демонстрациялық құрал: имитацияланған қоңыраулар мен SMS тек осы құрылғыда көрсетіледі, барлық деректер телефонда қалады, ешбір дерек жүктелмейді. Қабылдау түймесін басу арқылы құпиялық саясатын оқып, қабылдағаныңызды растайсыз.",
        "Толық саясатты көру",
        "Қабылдау және жалғастыру",
        "Қабылдамау және шығу"),
    "values-ne-rIN": (
        "गोपनीयता सूचना",
        "QCall स्थानीय डेमो उपकरण हो: नक्कली कल र SMS यस उपकरणमा मात्र देखाइन्छ र सबै डाटा तपाईंको फोनमै रहन्छ, कुनै पनि डाटा अपलोड हुँदैन। सहमत थिच्दा तपाईंले गोपनीयता नीति पढी स्वीकार गरेको पुष्टि गर्नुहुन्छ।",
        "पूरा गोपनीयता नीति हेर्नुहोस्",
        "सहमत हुनुहोस् र जारी राख्नुहोस्",
        "अस्वीकार गर्नुहोस् र बाहिर निस्कनुहोस्"),
    "values-ne-rNP": None,
    "values-sr-rSP": (
        "Политика приватности",
        "QCall је локални демонстрациони алат: симулирани позиви и СМС приказују се само на овом уређају, а сви подаци остају на телефону — ништа се не отпрема. додиривањем Прихвати потврђујете да сте прочитали и прихватили политику приватности.",
        "Погледајте целу политику",
        "Прихвати и настави",
        "Одбиј и изађи"),
}

SNIPPET = """    <string name="privacy_dialog_title">{t}</string>
    <string name="privacy_dialog_body">{b}</string>
    <string name="privacy_dialog_link">{l}</string>
    <string name="privacy_dialog_agree">{a}</string>
    <string name="privacy_dialog_disagree">{d}</string>
"""

added, skipped, missing = [], [], []
for d in sorted(os.listdir(RES)):
    if not d.startswith("values"):
        continue
    tr = T.get(d)
    if tr is None:
        # 未提供翻译的语言：回落到英文默认（保证键存在，编译不炸）
        tr = T["values"]
        reason = "(回落英文)"
    else:
        reason = ""
    path = os.path.join(RES, d, "strings.xml")
    if not os.path.exists(path):
        missing.append(d)
        continue
    with io.open(path, encoding="utf-8") as f:
        content = f.read()
    if "privacy_dialog_title" in content:
        skipped.append(d)
        continue
    snippet = SNIPPET.format(t=tr[0], b=tr[1], l=tr[2], a=tr[3], d=tr[4])
    # XML 转义 & 和 <
    snippet = snippet.replace("&", "&amp;").replace("<string", "<string")  # &amp; 只应转内容，简单起见内容里没有 & 和 <
    idx = content.rfind("</resources>")
    if idx == -1:
        missing.append(d); continue
    content = content[:idx] + snippet + content[idx:]
    with io.open(path, "w", encoding="utf-8") as f:
        f.write(content)
    added.append(d + reason)

print("已注入 %d 个语言目录" % len(added))
print("跳过(已存在):", skipped)
print("缺 strings.xml:", missing)
