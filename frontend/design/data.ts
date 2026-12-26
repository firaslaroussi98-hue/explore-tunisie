import type { Language } from '@shared/languages';

export type Shown = Exclude<Language, 'en'>;
type Words = Record<Shown, string>;
const photo = (name: string) => new URL(`./photos/${name}.webp`, import.meta.url).href;

/** The photos and the place are real. Activities, providers, prices and positions are examples. */
export const photos = {
  arch: photo('arch'), quarry: photo('quarry'), beach: photo('beach'), port: photo('port'), zembra: photo('zembra'),
  water: photo('water'), cape: photo('cape'), slope: photo('slope'), fishing: photo('fishing'), fields: photo('fields'),
};

export interface Outing {
  id: number;
  title: Words;
  summary: Words;
  photo: keyof typeof photos;
  alt: Words;
  kind: Words;
  minutes: number;
  price: number;
  group: number;
  provider: Words;
  at: [number, number];
}

export const outings: Outing[] = [
  { id: 1, photo: 'cape', at: [11.046, 37.088], minutes: 180, price: 65_000, group: 8,
    title: { fr: 'En kayak au pied des falaises', ar: 'بالكاياك عند سفح الجرف' },
    summary: { fr: 'On longe le cap depuis l’eau, avec une pause baignade dans une crique.', ar: 'نتبع الرأس من جهة البحر، مع وقفة للسباحة في خليج صغير.' },
    alt: { fr: 'Falaise ocre et eau claire au cap', ar: 'جرف بلون المغرة ومياه صافية عند الرأس' },
    kind: { fr: 'Activités nautiques', ar: 'أنشطة مائية' }, provider: { fr: 'Club nautique (exemple)', ar: 'نادٍ بحري (مثال)' } },
  { id: 2, photo: 'zembra', at: [10.86, 37.128], minutes: 150, price: 80_000, group: 10,
    title: { fr: 'Coucher de soleil face à Zembra', ar: 'الغروب قبالة جزيرة زمبرة' },
    summary: { fr: 'Une sortie en bateau à l’heure où l’île devient une silhouette.', ar: 'جولة بالقارب حين تصير الجزيرة ظلًّا في الأفق.' },
    alt: { fr: 'L’île de Zembra au coucher du soleil', ar: 'جزيرة زمبرة عند الغروب' },
    kind: { fr: 'Sorties en bateau', ar: 'رحلات بحرية' }, provider: { fr: 'Patron pêcheur (exemple)', ar: 'ربّان صيّاد (مثال)' } },
  { id: 3, photo: 'quarry', at: [10.99, 37.06], minutes: 90, price: 30_000, group: 12,
    title: { fr: 'Les carrières antiques, racontées sur place', ar: 'حكاية المقاطع الأثرية في مكانها' },
    summary: { fr: 'La pierre taillée au bord de l’eau, expliquée par un guide du village.', ar: 'حجارة قُطعت على شاطئ البحر، يشرحها دليل من القرية.' },
    alt: { fr: 'Ouverture dans la roche des carrières', ar: 'فتحة في صخر المقاطع' },
    kind: { fr: 'Visites guidées', ar: 'جولات مرشدة' }, provider: { fr: 'Guide du village (exemple)', ar: 'دليل من القرية (مثال)' } },
  { id: 4, photo: 'slope', at: [11.036, 37.057], minutes: 240, price: 40_000, group: 10,
    title: { fr: 'Marche sur le djebel', ar: 'مشي فوق الجبل' },
    summary: { fr: 'Un sentier entre maquis et vue sur la mer des deux côtés.', ar: 'مسلك بين الأحراش وإطلالة على البحر من الجهتين.' },
    alt: { fr: 'Pente du djebel El Haouaria au-dessus de la mer', ar: 'سفح جبل الهوارية فوق البحر' },
    kind: { fr: 'Randonnée & nature', ar: 'المشي في الطبيعة' }, provider: { fr: 'Guide de randonnée (exemple)', ar: 'دليل مشي (مثال)' } },
  { id: 5, photo: 'fishing', at: [10.903, 37.024], minutes: 210, price: 55_000, group: 4,
    title: { fr: 'Pêche au lever du jour', ar: 'صيد مع طلوع النهار' },
    summary: { fr: 'Les gestes de la pêche à la ligne, puis le retour au port.', ar: 'تعلّم الصيد بالصنّارة ثم العودة إلى الميناء.' },
    alt: { fr: 'Pêcheur à la ligne sur la digue', ar: 'صيّاد على حاجز الميناء' },
    kind: { fr: 'Sorties en bateau', ar: 'رحلات بحرية' }, provider: { fr: 'Patron pêcheur (exemple)', ar: 'ربّان صيّاد (مثال)' } },
  { id: 6, photo: 'water', at: [11.081, 37.043], minutes: 120, price: 45_000, group: 6,
    title: { fr: 'Masque et tuba sur les rochers', ar: 'سباحة بالقناع بين الصخور' },
    summary: { fr: 'Une eau peu profonde, idéale pour une première fois.', ar: 'مياه قليلة العمق، مناسبة لأول تجربة.' },
    alt: { fr: 'Rochers dans une eau turquoise', ar: 'صخور في مياه فيروزية' },
    kind: { fr: 'Activités nautiques', ar: 'أنشطة مائية' }, provider: { fr: 'Club nautique (exemple)', ar: 'نادٍ بحري (مثال)' } },
];

export const words = {
  fr: {
    site: 'Explore Tunisia', activities: 'Activités', signIn: 'Se connecter', otherLanguage: 'العربية', example: 'Maquette : photos réelles, activités et prix d’exemple',
    homeTitle: 'El Haouaria, côté mer', homeText: 'Des sorties menées par ceux qui vivent ici, à la pointe du Cap Bon.',
    chartTitle: 'Autour d’El Haouaria', chartText: 'Choisissez un numéro sur la carte. Chaque sortie est menée par un prestataire local dont nous avons vérifié les documents.',
    what: 'Que voulez-vous faire ?', when: 'Date', anyDay: 'Toutes les dates', find: 'Chercher', place: 'Lieu', all: 'Toutes',
    category: 'Catégorie', price: 'Prix', duration: 'Durée', group: 'Groupe', language: 'Langue', anyPrice: 'Tous les prix', anyTime: 'Toutes les durées',
    outings: 'À faire près de l’eau', seeAll: 'Voir toutes les activités', upTo: (n: number) => `${n} personnes au plus`, results: (n: number) => `${n} activités`,
    from: 'À partir de', person: 'par personne', by: 'Avec', verified: 'Documents vérifiés', placeTitle: 'Là où la Tunisie est la plus proche de la Sicile',
    placeText: 'Des carrières antiques au bord de l’eau, des criques claires et une longue tradition de fauconnerie.', placeLink: 'Découvrir El Haouaria',
    ideas: 'Par envie', who: 'Qui vous emmène', whoText: 'Avant sa première sortie, chaque prestataire nous montre son identité, son registre et, en mer, son autorisation.',
    about: 'La sortie', aboutText: 'On se retrouve au port, on règle les gilets, puis on longe la côte tranquillement. À mi-chemin, une pause dans une crique permet de se baigner. Retour par le même chemin, avec le vent dans le dos si la mer le veut bien.',
    plan: 'Le déroulement', steps: ['Accueil et consignes au port', 'Le long des falaises', 'Pause baignade', 'Retour au port'], included: 'Compris', includedText: 'Kayak, gilet, guide, eau',
    bring: 'À prévoir', bringText: 'Savoir nager, maillot, chaussures qui vont dans l’eau', cancel: 'Annulation', cancelText: 'Remboursement complet jusqu’à 24 h avant', meet: 'Point de rencontre', meetText: 'Le port',
    choose: 'Choisir une date', map: 'Carte', list: 'Liste', filters: 'Filtres', approx: 'Positions approximatives', number: 'N°', outing: 'Sortie', near: 'Aussi dans le coin',
  },
  ar: {
    site: 'Explore Tunisia', activities: 'الأنشطة', signIn: 'تسجيل الدخول', otherLanguage: 'Français', example: 'نموذج: الصور حقيقية، والأنشطة والأسعار أمثلة',
    homeTitle: 'الهوارية من جهة البحر', homeText: 'جولات يقودها أهل المكان، في أقصى الوطن القبلي.',
    chartTitle: 'حول الهوارية', chartText: 'اختر رقمًا على الخريطة. يقود كلَّ جولة مقدّمُ خدمات محلي تحققنا من وثائقه.',
    what: 'ماذا تريد أن تفعل؟', when: 'التاريخ', anyDay: 'كل التواريخ', find: 'بحث', place: 'المكان', all: 'الكل',
    category: 'الفئة', price: 'السعر', duration: 'المدة', group: 'المجموعة', language: 'اللغة', anyPrice: 'كل الأسعار', anyTime: 'كل المدد',
    outings: 'أنشطة قرب الماء', seeAll: 'عرض كل الأنشطة', upTo: (n: number) => `${n} أشخاص على الأكثر`, results: (n: number) => `${n} أنشطة`,
    from: 'ابتداءً من', person: 'للشخص الواحد', by: 'مع', verified: 'وثائق موثّقة', placeTitle: 'حيث تكون تونس أقرب ما يكون إلى صقلية',
    placeText: 'مقاطع حجارة أثرية على شاطئ البحر، وخلجان صافية، وتقليد عريق في الصيد بالصقور.', placeLink: 'اكتشف الهوارية',
    ideas: 'حسب الرغبة', who: 'من يرافقك', whoText: 'قبل أول جولة، يقدّم لنا كل مقدّم خدمات هويته وسجله، ورخصته إن كان النشاط في البحر.',
    about: 'الجولة', aboutText: 'نلتقي في الميناء ونضبط سترات النجاة، ثم نسير بمحاذاة الساحل بهدوء. في منتصف الطريق نتوقف في خليج صغير للسباحة، ونعود من الطريق نفسه.',
    plan: 'مراحل الجولة', steps: ['الاستقبال والتعليمات في الميناء', 'بمحاذاة الجرف', 'وقفة للسباحة', 'العودة إلى الميناء'], included: 'يشمل السعر', includedText: 'كاياك، سترة نجاة، مرشد، ماء',
    bring: 'ما يلزم', bringText: 'إتقان السباحة، ملابس سباحة، حذاء يتحمل الماء', cancel: 'الإلغاء', cancelText: 'استرجاع كامل المبلغ حتى 24 ساعة قبل الموعد', meet: 'نقطة اللقاء', meetText: 'الميناء',
    choose: 'اختيار تاريخ', map: 'الخريطة', list: 'القائمة', filters: 'التصفية', approx: 'المواقع تقريبية', number: 'رقم', outing: 'الجولة', near: 'قريبًا من هنا',
  },
};
export const kinds = [...new Map(outings.map((outing) => [outing.kind.fr, outing.kind])).values()];
export interface ScreenProps { language: Shown; go: (page: 'home' | 'search' | 'activity') => string }
