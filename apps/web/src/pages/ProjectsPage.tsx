
import { useState } from 'react';
import { FolderKanban, Plus, Pencil, Trash2, Check, X } from 'lucide-react';
import { api } from '../api/client';
import { useWorkspace } from '../workspace/WorkspaceContext';
import type { Project } from '../types';
import { InlineError, Loading, PageHeading, EmptyState } from '../components/Feedback';
import { Modal } from '../components/Modal';

export function ProjectsPage() {
  const { projects, selectedProject, selectProject, refreshProjects, loading } = useWorkspace();

  const [showModal, setShowModal] = useState(false);
  const [editing, setEditing] = useState<Project | null>(null);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [deletingId, setDeletingId] = useState('');

  function openCreate() {
    setEditing(null);
    setName('');
    setDescription('');
    setError('');
    setShowModal(true);
  }

  function openEdit(project: Project) {
    setEditing(project);
    setName(project.name);
    setDescription(project.description ?? '');
    setError('');
    setShowModal(true);
  }

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    setError('');

    try {
      if (editing) {
        await api.updateProject(editing.id, {
          name: name.trim(),
          description: description.trim(),
        });
      } else {
        await api.createProject({
          name: name.trim(),
          description: description.trim(),
        });
      }

      await refreshProjects();
      setShowModal(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save project.');
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete(project: Project) {
    const confirmed = window.confirm(
      `Delete "${project.name}"? Its monitors and project data may also be affected.`,
    );
    if (!confirmed) return;

    setDeletingId(project.id);
    setError('');

    try {
      await api.deleteProject(project.id);
      await refreshProjects();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to delete project.');
    } finally {
      setDeletingId('');
    }
  }

  return (
    <div className="page-content">
      <PageHeading
        title="Projects"
        detail="Organize your API monitors into workspaces."
      />

      <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 20 }}>
        <button className="btn btn-primary" onClick={openCreate}>
          <Plus size={16} style={{ verticalAlign: 'middle', marginRight: 6 }} />
          Create project
        </button>
      </div>

      {error && <InlineError message={error} />}

      {loading ? (
        <Loading label="Loading projects..." />
      ) : projects.length === 0 ? (
        <EmptyState
          title="No projects yet"
          detail="Create your first project to organize your API monitoring."
        />
      ) : (
        <div className="project-grid">
          {projects.map((project) => {
            const active = selectedProject?.id === project.id;

            return (
              <div className="card project-card" key={project.id}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  <div
                    style={{
                      width: 43,
                      height: 43,
                      borderRadius: 11,
                      background: '#FDECEF',
                      color: '#D9364F',
                      display: 'grid',
                      placeItems: 'center',
                    }}
                  >
                    <FolderKanban size={21} />
                  </div>

                  {active && (
                    <span className="status status-success">
                      <Check size={13} /> Active
                    </span>
                  )}
                </div>

                <h3 style={{ marginTop: 19, marginBottom: 7 }}>{project.name}</h3>

                <p style={{ color: '#697586', fontSize: 13, minHeight: 40 }}>
                  {project.description || 'No project description provided.'}
                </p>

                <div style={{ color: '#98A2B3', fontSize: 11, marginBottom: 18 }}>
                  Created {new Date(project.createdAt).toLocaleDateString()}
                </div>

                <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                  {!active && (
                    <button className="btn btn-primary" onClick={() => selectProject(project.id)}>
                      Select workspace
                    </button>
                  )}

                  <button className="btn btn-secondary" onClick={() => openEdit(project)}>
                    <Pencil size={14} /> Edit
                  </button>

                  <button
                    className="btn btn-secondary"
                    disabled={deletingId === project.id}
                    onClick={() => void handleDelete(project)}
                    aria-label={`Delete ${project.name}`}
                  >
                    <Trash2 size={14} />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {showModal && (
        <Modal
          title={editing ? 'Edit project' : 'Create project'}
          onClose={() => setShowModal(false)}
        >
          <form onSubmit={(event) => void handleSubmit(event)}>
            <div className="form-field" style={{ marginBottom: 17 }}>
              <label htmlFor="project-name">Project name</label>
              <input
                id="project-name"
                value={name}
                onChange={(event) => setName(event.target.value)}
                placeholder="e.g. Production APIs"
                required
                maxLength={100}
              />
            </div>

            <div className="form-field" style={{ marginBottom: 20 }}>
              <label htmlFor="project-description">Description</label>
              <textarea
                id="project-description"
                value={description}
                onChange={(event) => setDescription(event.target.value)}
                placeholder="Describe what this project monitors..."
                rows={4}
                maxLength={500}
              />
            </div>

            {error && <InlineError message={error} />}

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => setShowModal(false)}
              >
                <X size={15} /> Cancel
              </button>

              <button
                type="submit"
                className="btn btn-primary"
                disabled={saving || !name.trim()}
              >
                {saving ? 'Saving...' : editing ? 'Save changes' : 'Create project'}
              </button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
}
