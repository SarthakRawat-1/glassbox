import { LucideIcon } from "lucide-react";

export function PageHeader({
  eyebrow,
  title,
  description,
  children,
}: {
  icon: LucideIcon;
  eyebrow: string;
  title: string;
  description: string;
  children?: React.ReactNode;
}) {
  return (
    <div className="mb-8 flex flex-col justify-between gap-5 border-b border-white/[0.07] pb-6 xl:flex-row xl:items-end">
      <div>
        <p className="mb-3 text-sm text-muted-foreground">{eyebrow}</p>
        <h1 className="max-w-4xl text-3xl font-semibold leading-tight md:text-4xl">{title}</h1>
        <p className="mt-3 max-w-2xl text-sm leading-6 text-muted-foreground">{description}</p>
      </div>
      {children ? <div className="shrink-0">{children}</div> : null}
    </div>
  );
}
