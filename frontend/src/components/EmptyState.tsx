type Props = {
  icon: string;
  title: string;
  description: string;
};

export default function EmptyState({ icon, title, description }: Props) {
  return (
    <div className="empty-state">
      <span className="empty-icon" aria-hidden="true">{icon}</span>
      <strong>{title}</strong>
      <span>{description}</span>
    </div>
  );
}
