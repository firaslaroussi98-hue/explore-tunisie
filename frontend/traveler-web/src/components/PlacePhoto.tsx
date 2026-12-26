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

export function PlacePhoto({ picture, sizes, className, first = false, decorative = false }: Props) {
  const language = useLanguage();
  return (
    <img src={picture.src} srcSet={picture.srcSet} sizes={sizes} width={picture.width} height={picture.height}
         alt={decorative ? '' : picture.alt[language]} className={className}
         loading={first ? 'eager' : 'lazy'} fetchPriority={first ? 'high' : 'auto'} />
  );
}
