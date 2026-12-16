import logo2 from '../assets/logo2.png';

export function BrandLogo({ size = 'md' }) {
  const heightClass = size === 'lg' ? 'h-10' : 'h-8';
  return (
    <div className="inline-flex items-center">
      <img
        src={logo2}
        alt="Infoveri"
        className={`${heightClass} w-auto object-contain`}
      />
    </div>
  );
}
