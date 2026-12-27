const most = 30;
let open = 0;

const page = `<!DOCTYPE html><html lang="fr"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Explore Tunisia</title>
<p>Le site reçoit beaucoup de visites. Réessayez dans quelques secondes.
<p lang="ar" dir="rtl">الموقع يستقبل زيارات كثيرة. أعد المحاولة بعد بضع ثوانٍ.
<p lang="en">The site has many visitors right now. Try again in a few seconds.`;

/** A page prepared after a quarter of a minute helps nobody: beyond this number the next visitors are told at once. */
export async function unlessBusy(work: () => Promise<Response>): Promise<Response> {
  if (open >= most) {
    return new Response(page, { status: 503, headers: { 'Content-Type': 'text/html; charset=utf-8', 'Retry-After': '5', 'Cache-Control': 'no-store' } });
  }
  open++;
  try {
    return await work();
  } finally {
    open--;
  }
}
