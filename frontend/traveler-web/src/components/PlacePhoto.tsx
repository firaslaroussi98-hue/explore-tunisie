import { preload } from 'react-dom';
import type { Picture } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';

interface Props {
  picture: Picture;
  sizes: string;
  className?: string;
  /** The first photo of a page: loaded before everything else. */
  first?: boolean;
  decorative?: boolean;
}

const upright = '(max-width: 40rem) and (orientation: portrait)';

export function PlacePhoto({ picture, sizes, className, first = false, decorative = false }: Props) {
  const language = useLanguage();
  const image = (
    <img src={picture.src} srcSet={picture.srcSet} sizes={sizes} width={picture.width} height={picture.height}
         alt={decorative ? '' : picture.alt[language]} className={className}
         loading={first ? 'eager' : 'lazy'} fetchPriority={first ? 'high' : 'auto'} />
  );
  if (!first || !picture.tall) return image;
  // A browser finds a photo inside <picture> only after the scripts, so the head of the page announces it.
  preload(picture.tall, { as: 'image', type: 'image/avif', fetchPriority: 'high', media: upright });
  return <picture><source type="image/avif" media={upright} srcSet={picture.tall} />{image}</picture>;
}
