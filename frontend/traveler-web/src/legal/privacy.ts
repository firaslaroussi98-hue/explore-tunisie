import type { Language } from '@shared/languages';
import type { Part } from '.';

/** What the site really keeps. Change it together with docs/security.md. A lawyer must approve it: see docs/legal-questions.md. */
export const privacy: Record<Language, Part[]> = {
  fr: [
    { title: 'Qui est responsable', text: ['{owner} est responsable des données personnelles sur {site}. La page Contact dit comment nous écrire.'] },
    { title: 'Ce que nous gardons, et pourquoi', points: [
      'Votre compte : nom, e-mail et langue, pour vous reconnaître et vous écrire.',
      'Vos réservations : la date, le nombre de personnes, le nom et le téléphone de la personne à contacter et, si vous demandez que l’on vienne vous chercher, votre hôtel ou adresse, pour que la sortie ait lieu.',
      'Vos paiements : le montant, la date et le résultat. Le numéro de votre carte reste chez le partenaire de paiement.',
      'Vos avis : la note et le texte, publiés sans votre nom.',
      'Pour les prestataires : les informations de l’entreprise, les documents de vérification et les coordonnées bancaires, pour vérifier l’activité et envoyer les revenus.',
      'Un journal de sécurité : les connexions et les décisions de l’équipe, pour trouver les abus.'] },
    { title: 'Qui peut les voir', points: [
      'Le prestataire voit le nom et le téléphone de la personne à contacter, et l’adresse où venir vous chercher, seulement quand la réservation est confirmée.',
      'Si vous réservez en venant d’un hôtel partenaire, la réservation garde le nom de cet hôtel. Il voit l’activité, le mois et sa part, jamais votre nom ni la date exacte.',
      'Dans notre équipe, chacun ne voit que ce que demande son travail. Seules les personnes des finances ouvrent les coordonnées bancaires, et chaque ouverture est notée.',
      'Le partenaire de paiement et la société qui achemine nos e-mails reçoivent ce qu’il leur faut, rien de plus.',
      'Nous ne vendons aucune donnée. Le site n’a ni publicité ni outil qui vous suit.'] },
    { title: 'Votre position', text: ['Si vous choisissez « Près de moi », votre navigateur demande votre accord. La position est arrondie à environ 1 km avant de quitter votre appareil, sert à trier les activités et n’est ni enregistrée ni transmise à une autre société. La carte des activités vient de notre propre serveur.'] },
    { title: 'L’assistant', text: ['Ce que vous écrivez à l’assistant est lu par une IA sur notre propre serveur, sans votre nom ni votre compte. Rien n’en est conservé ni transmis à une autre entreprise : nous comptons seulement combien de messages arrivent et sur quel sujet.'] },
    { title: 'Cookies', text: ['Le site utilise les cookies nécessaires pour rester connecté et protéger les formulaires. Si vous arrivez par le lien d’un hôtel partenaire, un autre cookie peut retenir cet hôtel pendant 7 jours, seulement si vous dites oui. Sinon, l’hôtel compte pour cette visite et rien n’est enregistré sur votre appareil. Vous pouvez changer d’avis au bas de cette page ou au moment de réserver. Le lien vers une carte ouvre un autre site, avec ses propres règles ; rien ne lui est envoyé avant votre clic.'] },
    { title: 'Combien de temps', points: [
      'Quand vous fermez votre compte, il part dans nos archives pendant un an, pour pouvoir être rétabli. Ensuite votre nom, votre e-mail, votre téléphone, vos adresses de prise en charge et les textes de vos avis sont effacés. Les réservations et les paiements restent sans votre nom.',
      'Un avis que vous retirez quitte le site tout de suite ; son texte est effacé après un an.',
      'Les documents d’une demande refusée sont supprimés après 90 jours, et ceux d’une demande jamais envoyée après 90 jours sans changement.',
      'Les traces de connexion sont gardées 90 jours.'] },
    { title: 'Vos droits', text: ['Vous pouvez voir et corriger vos données, vous opposer à leur usage et demander leur effacement. Votre nom, votre e-mail et votre mot de passe se changent dans « Mon compte », où vous pouvez aussi fermer le compte. Pour le reste, écrivez-nous. Vous pouvez aussi saisir l’Instance nationale de protection des données personnelles (INPDP).'] },
    { title: 'Comment nous les protégeons', text: ['Les échanges avec le site sont chiffrés, l’équipe se connecte en deux étapes, et les documents et coordonnées bancaires sont gardés à part. Les coordonnées bancaires sont en plus chiffrées une par une.'] },
  ],
  ar: [
    { title: 'من المسؤول', text: ['{owner} هو المسؤول عن المعطيات الشخصية على {site}. تبيّن صفحة الاتصال كيف تكتب إلينا.'] },
    { title: 'ما نحتفظ به ولماذا', points: [
      'حسابك: الاسم والبريد الإلكتروني واللغة، للتعرف عليك والكتابة إليك.',
      'حجوزاتك: الموعد وعدد الأشخاص واسم وهاتف الشخص الذي نتصل به، وفندقك أو عنوانك إذا طلبت أن نأتي لأخذك، حتى تتم الرحلة.',
      'مدفوعاتك: المبلغ والتاريخ والنتيجة. يبقى رقم بطاقتك عند شريك الدفع.',
      'تقييماتك: الدرجة والنص، ويُنشران دون اسمك.',
      'لمقدمي الأنشطة: معلومات المؤسسة ووثائق التحقق والبيانات البنكية، للتحقق من النشاط وإرسال المداخيل.',
      'سجل أمان: عمليات الدخول وقرارات الفريق، لكشف التجاوزات.'] },
    { title: 'من يمكنه رؤيتها', points: [
      'يرى مقدم النشاط اسم وهاتف الشخص الذي نتصل به والعنوان الذي يأخذك منه، فقط بعد تأكيد الحجز.',
      'إذا حجزت بعد وصولك عن طريق فندق شريك، يحتفظ الحجز باسم هذا الفندق. يرى الفندق النشاط والشهر وحصته، ولا يرى أبدًا اسمك ولا التاريخ الدقيق.',
      'في فريقنا لا يرى كل شخص إلا ما يتطلبه عمله. لا يفتح البيانات البنكية إلا المكلفون بالمالية، وتُسجَّل كل عملية فتح.',
      'يستلم شريك الدفع والشركة التي توصل رسائلنا ما يحتاجان إليه فقط.',
      'لا نبيع أي معطيات. لا توجد في الموقع إعلانات ولا أدوات تتبع.'] },
    { title: 'موقعك', text: ['إذا اخترت «بالقرب مني» يطلب متصفحك موافقتك. يُقرَّب الموقع إلى نحو كيلومتر واحد قبل أن يغادر جهازك، ويُستعمل لترتيب الأنشطة، ولا يُحفظ ولا يُرسل إلى شركة أخرى. خريطة الأنشطة تأتي من خادمنا الخاص.'] },
    { title: 'المساعد', text: ['ما تكتبه للمساعد يقرؤه ذكاء اصطناعي على خادمنا الخاص، دون اسمك ولا حسابك. لا نحتفظ بشيء منه ولا نرسله إلى شركة أخرى: نعدّ فقط كم رسالة تصل وعن أي موضوع.'] },
    { title: 'ملفات تعريف الارتباط', text: ['يستعمل الموقع الملفات اللازمة لإبقائك متصلًا وحماية الاستمارات. إذا وصلت عبر رابط فندق شريك، يمكن لملف آخر أن يتذكر هذا الفندق لمدة 7 أيام، فقط إذا وافقت. وإلا يُحتسب الفندق لهذه الزيارة ولا يُحفظ شيء على جهازك. يمكنك تغيير رأيك في أسفل هذه الصفحة أو عند الحجز. رابط الخريطة يفتح موقعًا آخر له قواعده، ولا يُرسل إليه شيء قبل أن تضغط عليه.'] },
    { title: 'إلى متى', points: [
      'عندما تغلق حسابك ينتقل إلى أرشيفنا لمدة سنة حتى تمكن استعادته. بعد ذلك يُمحى اسمك وبريدك الإلكتروني وهاتفك وعناوين أخذك ونصوص تقييماتك. وتبقى الحجوزات والمدفوعات دون اسمك.',
      'التقييم الذي تسحبه يختفي من الموقع فورًا، ويُمحى نصه بعد سنة.',
      'تُحذف وثائق الطلب المرفوض بعد 90 يومًا، ووثائق الطلب الذي لم يُرسل بعد 90 يومًا دون تغيير.',
      'تُحفظ آثار الدخول 90 يومًا.'] },
    { title: 'حقوقك', text: ['يمكنك الاطلاع على معطياتك وتصحيحها والاعتراض على استعمالها وطلب محوها. تغيّر اسمك وبريدك وكلمة السر في «حسابي»، حيث يمكنك أيضًا إغلاق الحساب. ولما عدا ذلك اكتب إلينا. ويمكنك أيضًا اللجوء إلى الهيئة الوطنية لحماية المعطيات الشخصية.'] },
    { title: 'كيف نحميها', text: ['الاتصال بالموقع مشفّر، ويسجّل الفريق دخوله على مرحلتين، وتُحفظ الوثائق والبيانات البنكية منفصلة. والبيانات البنكية مشفّرة أيضًا واحدة بواحدة.'] },
  ],
  en: [
    { title: 'Who is responsible', text: ['{owner} is responsible for the personal data on {site}. The Contact page says how to write to us.'] },
    { title: 'What we keep, and why', points: [
      'Your account: name, email and language, to recognise you and write to you.',
      'Your bookings: the date, the number of people, the name and phone of the contact person and, if you ask to be picked up, your hotel or address, so that the outing can take place.',
      'Your payments: the amount, the date and the result. The number of your card stays with the payment partner.',
      'Your reviews: the rating and the text, published without your name.',
      'For providers: the details of the business, the documents for our check and the bank details, to check the activity and send the earnings.',
      'A security log: logins and decisions of the team, to find abuse.'] },
    { title: 'Who can see it', points: [
      'The provider sees the name and phone of the contact person, and the address to pick you up, only once the booking is confirmed.',
      'If you book after coming from a partner hotel, the booking keeps which hotel it was. The hotel sees the activity, the month and its share, never your name or the exact date.',
      'In our team, everyone sees only what their work needs. Only finance opens bank details, and each opening is written down.',
      'The payment partner and the company that carries our emails receive what they need, nothing more.',
      'We sell no data. The site has no advertising and no tool that follows you.'] },
    { title: 'Your position', text: ['If you choose “Near me”, your browser asks for your permission. The position is rounded to about 1 km before it leaves your device, serves to sort the activities, and is neither stored nor passed to another company. The map of the activities comes from our own server.'] },
    { title: 'The assistant', text: ['What you write to the assistant is read by an AI on our own server, without your name or your account. Nothing of it is kept or passed to another company: we only count how many messages arrive and on which topic.'] },
    { title: 'Cookies', text: ['The site uses the cookies that keep you signed in and protect the forms. If you arrive through the link of a partner hotel, another cookie can remember that hotel for 7 days, only if you say yes. Otherwise the hotel counts for this visit and nothing is stored on your device. You can change your mind at the bottom of this page or when you book. The link to a map opens another site with its own rules; nothing is sent to it before you click.'] },
    { title: 'For how long', points: [
      'When you close your account, it stays in our archive for a year so that it can be restored. Then your name, email, phone, pickup addresses and the texts of your reviews are erased. Bookings and payments stay without your name.',
      'A review that you take back leaves the site at once; its text is erased after a year.',
      'The documents of a refused application are deleted after 90 days, and those of an application that was never sent after 90 days without a change.',
      'Traces of logins are kept for 90 days.'] },
    { title: 'Your rights', text: ['You can see and correct your data, object to its use and ask us to erase it. You change your name, email and password in “My account”, where you can also close the account. For anything else, write to us. You can also turn to the Tunisian data protection authority (INPDP).'] },
    { title: 'How we protect it', text: ['The connection to the site is encrypted, the team signs in with two steps, and documents and bank details are kept apart. Bank details are also encrypted one by one.'] },
  ],
};
