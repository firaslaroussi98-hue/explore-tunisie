import type { Language } from '@shared/languages';
import type { Part } from '.';

/** Written by the developers from what the site really does. A lawyer must approve them: see docs/legal-questions.md. */
export const terms: Record<Language, Part[]> = {
  fr: [
    { title: 'Qui nous sommes', text: ['{site} est un site de {owner}. L’adresse, le registre et le contact sont sur la page Contact.', 'Ces conditions valent pour les voyageurs qui réservent et pour les prestataires qui proposent des activités.'] },
    { title: 'Notre rôle', text: [
      'Des prestataires locaux proposent et assurent les activités. Nous vérifions leurs documents et chaque activité avant la publication, nous montrons les dates, nous recevons les paiements et nous aidons en cas de problème.',
      'Le contrat pour la sortie elle-même est entre le voyageur et le prestataire. Le nom du prestataire est sur la page de chaque activité.'] },
    { title: 'Réserver et payer', points: [
      'Le prix affiché est en dinars tunisiens et par personne. Le total est affiché avant la réservation ; rien ne s’y ajoute.',
      'Vos places sont gardées pendant 15 minutes. La réservation est confirmée quand le paiement est reçu.',
      'Le paiement se fait sur la page sécurisée de notre partenaire de paiement. Nous ne voyons jamais le numéro de votre carte.',
      'Si un paiement arrive trop tard et que les places sont prises, tout est remboursé.'] },
    { title: 'Si vous annulez', rules: true, text: [
      'Le prestataire choisit une de ces règles pour chaque activité :',
      'La règle affichée quand vous réservez reste celle de votre réservation, même si elle change ensuite. Avant de confirmer une annulation, vous voyez le montant exact qui vous revient.',
      'Si vous ne venez pas, rien n’est remboursé.'] },
    { title: 'Si nous ou le prestataire annulons', text: [
      'Vous êtes remboursé en totalité quand le prestataire ou notre équipe annule la sortie. Un remboursement peut prendre quelques jours.',
      'Si une activité est suspendue pendant que votre réservation est payée, nous vous écrivons tout de suite. Votre paiement est gardé jusqu’à ce que notre équipe décide si la sortie a lieu.'] },
    { title: 'Pendant la sortie', points: [
      'Lisez la rubrique « À savoir » de l’activité, venez à l’heure et suivez les consignes de sécurité.',
      'Le prestataire est responsable du matériel, de l’encadrement et de la sécurité. Il annule quand la météo rend la sortie dangereuse.'] },
    { title: 'Avis', text: ['Seule une personne qui a participé peut donner un avis, dans les 30 jours. Nous vérifions chaque avis avant sa publication et nous ne montrons aucun nom. Nous refusons les insultes, les données personnelles et ce qui ne parle pas de l’activité. Un avis n’est jamais refusé parce qu’il est négatif.'] },
    { title: 'Pour les prestataires', points: [
      'Vos informations et vos documents sont exacts, et vos autorisations restent valables tant que vous proposez des activités.',
      'Vous honorez les dates ouvertes et vous notez qui est venu.',
      'Notre commission est retenue sur le prix payé par le voyageur. Chaque ligne est visible dans votre espace, et nous vous envoyons le reste par virement.',
      'Notre équipe peut suspendre un prestataire ou une activité pour des raisons de sécurité, de documents ou de plaintes. Vous pouvez nous en demander le motif.',
      'Vous pouvez fermer votre compte quand aucune réservation n’est ouverte et que rien n’est dû.'] },
    { title: 'Droit et réclamations', text: ['Écrivez-nous d’abord, avec le numéro de votre réservation : nous cherchons une solution. Le droit tunisien s’applique, et les droits que la loi donne aux consommateurs restent entiers.'] },
  ],
  ar: [
    { title: 'من نحن', text: ['{site} موقع تابع لـ{owner}. العنوان ورقم السجل ووسائل الاتصال موجودة في صفحة الاتصال.', 'تسري هذه الشروط على المسافرين الذين يحجزون وعلى مقدمي الأنشطة.'] },
    { title: 'دورنا', text: [
      'يعرض مقدمو أنشطة محليون هذه الأنشطة ويشرفون عليها. نحن نتحقق من وثائقهم ومن كل نشاط قبل نشره، ونعرض المواعيد، ونستلم المدفوعات، ونساعد عند حدوث مشكلة.',
      'عقد الرحلة نفسها يكون بين المسافر ومقدم النشاط. يظهر اسم مقدم النشاط في صفحة كل نشاط.'] },
    { title: 'الحجز والدفع', points: [
      'السعر المعروض بالدينار التونسي وللشخص الواحد. يظهر المجموع قبل الحجز ولا يُضاف إليه شيء.',
      'نحتفظ بأماكنك لمدة 15 دقيقة. يتأكد الحجز عند استلام الدفع.',
      'يتم الدفع في الصفحة الآمنة لشريك الدفع. لا نرى رقم بطاقتك أبدًا.',
      'إذا وصل الدفع متأخرًا وكانت الأماكن قد حُجزت، نعيد إليك كامل المبلغ.'] },
    { title: 'إذا ألغيت أنت', rules: true, text: [
      'يختار مقدم النشاط إحدى هذه القواعد لكل نشاط:',
      'القاعدة المعروضة عند الحجز تبقى قاعدة حجزك، حتى إن تغيّرت بعد ذلك. قبل تأكيد الإلغاء ترى المبلغ الذي يعود إليك بالضبط.',
      'إذا لم تحضر، لا يُعاد أي مبلغ.'] },
    { title: 'إذا ألغينا نحن أو مقدم النشاط', text: [
      'نعيد إليك كامل المبلغ عندما يلغي مقدم النشاط أو فريقنا الرحلة. قد يستغرق ذلك بضعة أيام.',
      'إذا عُلّق نشاط وكان حجزك مدفوعًا، نكتب إليك فورًا. نحتفظ بدفعتك حتى يقرر فريقنا هل ستتم الرحلة.'] },
    { title: 'أثناء الرحلة', points: [
      'اقرأ قسم «معلومات مهمة» في صفحة النشاط، واحضر في الموعد، واتبع تعليمات السلامة.',
      'مقدم النشاط مسؤول عن المعدات والتأطير والسلامة. وهو يلغي الرحلة عندما يجعلها الطقس خطرة.'] },
    { title: 'التقييمات', text: ['لا يكتب تقييمًا إلا من شارك في النشاط، خلال 30 يومًا. نراجع كل تقييم قبل نشره ولا نعرض أي اسم. نرفض الشتائم والمعلومات الشخصية وما لا يتعلق بالنشاط. لا نرفض أبدًا تقييمًا لأنه سلبي.'] },
    { title: 'لمقدمي الأنشطة', points: [
      'معلوماتك ووثائقك صحيحة، وتبقى رخصك سارية ما دمت تعرض أنشطة.',
      'تلتزم بالمواعيد المفتوحة وتسجّل من حضر.',
      'تُقتطع عمولتنا من السعر الذي يدفعه المسافر. كل عملية ظاهرة في فضائك، ونرسل إليك الباقي بتحويل بنكي.',
      'يمكن لفريقنا تعليق مقدم نشاط أو نشاط لأسباب تتعلق بالسلامة أو الوثائق أو الشكاوى. ويمكنك أن تسألنا عن السبب.',
      'يمكنك إغلاق حسابك عندما لا يبقى أي حجز مفتوح ولا أي مبلغ مستحق.'] },
    { title: 'القانون والشكاوى', text: ['اكتب إلينا أولًا مع رقم حجزك، وسنبحث عن حل. يُطبَّق القانون التونسي، وتبقى الحقوق التي يمنحها القانون للمستهلك كاملة.'] },
  ],
  en: [
    { title: 'Who we are', text: ['{site} is a site of {owner}. The address, the registration and how to reach us are on the Contact page.', 'These terms are for travelers who book and for providers who offer activities.'] },
    { title: 'Our role', text: [
      'Local providers offer and run the activities. We check their documents and each activity before it is published, show the dates, receive the payments and help when there is a problem.',
      'The contract for the outing itself is between the traveler and the provider. The name of the provider is on the page of each activity.'] },
    { title: 'Booking and paying', points: [
      'The price shown is in Tunisian dinars and per person. The total is shown before you book; nothing is added to it.',
      'Your places are held for 15 minutes. The booking is confirmed when the payment is received.',
      'You pay on the secure page of our payment partner. We never see the number of your card.',
      'If a payment arrives too late and the places are taken, you get everything back.'] },
    { title: 'If you cancel', rules: true, text: [
      'The provider chooses one of these rules for each activity:',
      'The rule shown when you book stays the rule of your booking, even if it changes later. Before you confirm a cancellation, you see the exact amount that comes back.',
      'If you do not come, nothing is refunded.'] },
    { title: 'If we or the provider cancel', text: [
      'You get everything back when the provider or our team cancels the outing. A refund can take a few days.',
      'If an activity is suspended while your booking is paid, we write to you at once. Your payment is kept until our team decides whether the outing takes place.'] },
    { title: 'During the outing', points: [
      'Read “Good to know” on the page of the activity, come on time and follow the safety instructions.',
      'The provider is responsible for the equipment, the guidance and the safety, and cancels when the weather makes the outing dangerous.'] },
    { title: 'Reviews', text: ['Only a person who took part can write a review, within 30 days. We check each review before it is published, and we show no name. We refuse insults, personal details and what is not about the activity. A review is never refused because it is negative.'] },
    { title: 'For providers', points: [
      'Your information and documents are correct, and your permits stay valid as long as you offer activities.',
      'You keep the dates that you opened, and you note who came.',
      'Our commission is taken from the price that the traveler pays. Every line is visible in your space, and we send you the rest by bank transfer.',
      'Our team can suspend a provider or an activity because of safety, documents or complaints. You can ask us for the reason.',
      'You can close your account when no booking is open and nothing is owed.'] },
    { title: 'Law and complaints', text: ['Write to us first, with the number of your booking: we look for a solution. Tunisian law applies, and the rights that the law gives to consumers stay complete.'] },
  ],
};
