import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import type { Project } from '../types';

interface WorkspaceContextValue {
  projects: Project[];
  selectedProject: Project | null;
  loading: boolean;
  selectProject: (projectId: string) => void;
  refreshProjects: () => Promise<void>;
}

const WorkspaceContext = createContext<WorkspaceContextValue | null>(null);
const storageKey = 'devguard.active-project';

export function WorkspaceProvider({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();
  const [projects, setProjects] = useState<Project[]>([]);
  const [activeId, setActiveId] = useState(() => localStorage.getItem(storageKey) ?? '');
  const [loading, setLoading] = useState(false);

  const refreshProjects = useCallback(async () => {
    if (!user) {
      setProjects([]);
      return;
    }
    setLoading(true);
    try {
      setProjects(await api.projects());
    } finally {
      setLoading(false);
    }
  }, [user]);

  useEffect(() => { void refreshProjects(); }, [refreshProjects]);

  const selectedProject = projects.find((project) => project.id === activeId) ?? projects[0] ?? null;
  useEffect(() => {
    if (selectedProject && selectedProject.id !== activeId) {
      setActiveId(selectedProject.id);
      localStorage.setItem(storageKey, selectedProject.id);
    } else if (!selectedProject) {
      localStorage.removeItem(storageKey);
    }
  }, [selectedProject, activeId]);

  const selectProject = useCallback((projectId: string) => {
    setActiveId(projectId);
    localStorage.setItem(storageKey, projectId);
  }, []);

  const value = useMemo(() => ({ projects, selectedProject, loading, selectProject, refreshProjects }),
    [projects, selectedProject, loading, selectProject, refreshProjects]);
  return <WorkspaceContext.Provider value={value}>{children}</WorkspaceContext.Provider>;
}

export function useWorkspace() {
  const context = useContext(WorkspaceContext);
  if (!context) throw new Error('useWorkspace must be used within WorkspaceProvider');
  return context;
}
