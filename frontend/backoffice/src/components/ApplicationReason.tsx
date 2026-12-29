/** What the team wrote about an application. */
export function ApplicationReason({ title, reason }: { title: string; reason: string | undefined }) {
  return (
    <section className="mb-8 border-s-4 border-sun py-2 ps-5">
      <h2 className="text-xl">{title}</h2>
      <p className="mt-2 whitespace-pre-line" dir="auto">{reason}</p>
    </section>
  );
}
