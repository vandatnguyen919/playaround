import { createBrowserRouter, RouterProvider } from 'react-router'
import './styles/tokens.css'
import './styles/base.css'
import AppShell from './layout/AppShell.tsx'
import { BuildPage, Placeholder } from './pages/Pages.tsx'
import SettingsPage from './pages/SettingsPage.tsx'
import BuildsPage from './pages/BuildsPage.tsx'
import SwitchesPage from './pages/SwitchesPage.tsx'
import ModsPage from './pages/ModsPage.tsx'
import CasePage from './pages/CasePage.tsx'
import KeycapsPage from './pages/KeycapsPage.tsx'
import AdminShell, { AdminPlaceholder } from './admin/AdminShell.tsx'
import SwitchEditPage from './admin/switches/SwitchEditPage.tsx'
import SoundLibraryPage from './admin/sounds/SoundLibraryPage.tsx'
import SiteFrame, { SitePlaceholder } from './site/SiteFrame.tsx'
import LibraryPage from './site/LibraryPage.tsx'
import SwitchPage from './site/SwitchPage.tsx'
import LandingPage from './site/LandingPage.tsx'
import SharedBuildPage from './site/SharedBuildPage.tsx'
import OnboardingPage from './onboarding/OnboardingPage.tsx'
import PlaygroundPage from './playground/PlaygroundPage.tsx'
import MyProfilePage from './profile/MyProfilePage.tsx'
import EditProfilePage from './profile/EditProfilePage.tsx'
import PublicProfilePage from './profile/PublicProfilePage.tsx'

// The KeyLab app, under /keylab. The gateway serves index.html for /keylab/**
// (SpaConfig), and main.tsx loads this chunk for those paths only.
const router = createBrowserRouter([
  {
    // The admin dashboard: its own frame, no app sidebar. keylab-api checks
    // the team role on every call; the pages only explain a missing one.
    path: '/keylab/admin',
    element: <AdminShell />,
    children: [
      { index: true, element: <AdminPlaceholder title="Overview" /> },
      { path: 'switches', element: <AdminPlaceholder title="Switches" /> },
      // "new" and an id share one route, so saving a new switch keeps the page.
      { path: 'switches/:id', element: <SwitchEditPage /> },
      { path: 'sounds', element: <SoundLibraryPage /> },
      { path: 'keycap-sets', element: <AdminPlaceholder title="Keycap sets" /> },
      { path: 'mods', element: <AdminPlaceholder title="Mods" /> },
      { path: 'users', element: <AdminPlaceholder title="Users" /> },
      { path: 'community', element: <AdminPlaceholder title="Community builds" /> },
      { path: 'reports', element: <AdminPlaceholder title="Reports" /> },
      { path: 'settings', element: <AdminPlaceholder title="Settings" /> },
      { path: '*', element: <AdminPlaceholder title="Nothing here" /> },
    ],
  },
  {
    // Onboarding (US-01): three questions, a frame of its own, once per account.
    path: '/keylab/onboarding',
    element: <OnboardingPage />,
  },
  {
    // The sound playground (US-14): a frame of its own, no app sidebar.
    // ?build=<id> plays a saved build; without it, the build being made.
    path: '/keylab/playground',
    element: <PlaygroundPage />,
  },
  {
    // The public site: marketing nav and footer, open to guests.
    path: '/keylab',
    element: <SiteFrame />,
    children: [
      // The landing page. /keylab itself is the builder (the app).
      { path: 'home', element: <LandingPage /> },
      { path: 'library', element: <LibraryPage /> },
      { path: 'library/:slug', element: <SwitchPage /> },
      // A build's link (US-09), open to guests.
      { path: 'b/:id', element: <SharedBuildPage /> },
      { path: 'pages/:page', element: <SitePlaceholder /> },
    ],
  },
  {
    path: '/keylab',
    element: <AppShell />,
    children: [
      { index: true, element: <BuildPage /> },
      { path: 'switches', element: <SwitchesPage /> },
      { path: 'mods', element: <ModsPage /> },
      { path: 'keycaps', element: <KeycapsPage /> },
      { path: 'case', element: <CasePage /> },
      { path: 'builds', element: <BuildsPage /> },
      // My profile (header from US-24; the rest is US-16) and Edit profile (US-24).
      { path: 'profile', element: <MyProfilePage /> },
      { path: 'profile/edit', element: <EditProfilePage /> },
      // Someone's public profile (US-17); guests welcome.
      { path: 'u/:username', element: <PublicProfilePage /> },
      // Settings: Privacy · Blocked accounts so far (US-23).
      { path: 'settings', element: <SettingsPage /> },
      { path: '*', element: <Placeholder label="404" title="Nothing here" /> },
    ],
  },
])

export default function KeylabApp() {
  return <RouterProvider router={router} />
}
