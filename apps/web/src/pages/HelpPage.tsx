
import { Activity, FolderPlus, Gauge, ShieldCheck, CircleHelp } from 'lucide-react';
import { PageHeading } from '../components/Feedback';

const guides = [
  {
    icon: FolderPlus,
    title: '1. Create a project',
    description: 'Go to Projects, create a project and give it a meaningful name. Projects help you organize the APIs you want to monitor.',
  },
  {
    icon: Activity,
    title: '2. Add an API monitor',
    description: 'Open Monitors, add a monitor, enter your API URL and select the HTTP method and expected status code.',
  },
  {
    icon: Gauge,
    title: '3. Run a health check',
    description: 'Run a check to see whether your API is responding. DevGuard AI records the response status and response time.',
  },
  {
    icon: ShieldCheck,
    title: '4. Understand your results',
    description: 'Use the dashboard and analytics pages to understand API availability, response times and failed checks.',
  },
];

export function HelpPage() {
  return (
    <div className="help-page">
      <PageHeading
        eyebrow="SUPPORT CENTER"
        title="Help & Quick Guide"
        detail="Everything you need to get started with DevGuard AI."
      />

      <div className="help-intro">
        <CircleHelp size={22} />
        <div>
          <strong>New to DevGuard AI?</strong>
          <p>Follow these simple steps to start monitoring your APIs.</p>
        </div>
      </div>

      <div className="help-grid">
        {guides.map(({ icon: Icon, title, description }) => (
          <article className="help-card" key={title}>
            <div className="help-icon">
              <Icon size={21} />
            </div>
            <h3>{title}</h3>
            <p>{description}</p>
          </article>
        ))}
      </div>
    </div>
  );
}
