import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard, FileText, Map, TrendingUp, BarChart3, Package,
  Users, LogOut, Menu, X, Route, ShieldCheck, UserCircle,
} from 'lucide-react';
import { useState } from 'react';
import { useAuth, ROLE_LABELS } from '../context/AuthContext';
import { displayName } from '../utils/dto';
import { Toaster } from 'react-hot-toast';

const NAV = [
  { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard, roles: ['ADMIN', 'PROJECT_MANAGER', 'ENGINEER', 'CONTRACTOR'] },
  { to: '/rfis', label: 'RFIs', icon: FileText, roles: ['ADMIN', 'PROJECT_MANAGER', 'ENGINEER', 'CONTRACTOR'] },
  { to: '/strip-view', label: 'Strip View', icon: Map, roles: ['ADMIN', 'PROJECT_MANAGER', 'ENGINEER', 'CONTRACTOR'] },
  { to: '/planned-vs-actual', label: 'Planned vs Actual', icon: TrendingUp, roles: ['ADMIN', 'PROJECT_MANAGER', 'ENGINEER'] },
  { to: '/reports', label: 'Reports', icon: BarChart3, roles: ['ADMIN', 'PROJECT_MANAGER', 'ENGINEER'] },
  { to: '/packages', label: 'Packages', icon: Package, roles: ['ADMIN', 'PROJECT_MANAGER', 'ENGINEER', 'CONTRACTOR'] },
  { to: '/profile', label: 'My Profile', icon: UserCircle, roles: ['ADMIN', 'PROJECT_MANAGER', 'ENGINEER', 'CONTRACTOR'] },
  { to: '/admin', label: 'Admin', icon: Users, roles: ['ADMIN'] },
];

function SidebarContent({ onNavigate }) {
  const { role, user, logout } = useAuth();
  const navigate = useNavigate();
  const items = NAV.filter((n) => n.roles.includes(role));
  return (
    <div className="flex h-full flex-col">
      <div className="flex items-center gap-3 px-5 pb-6 pt-6">
        <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-teal-500 text-white">
          <Route size={22} />
        </span>
        <div>
          <p className="text-lg font-extrabold leading-tight tracking-tight text-white">RoadFlow</p>
          <p className="text-[11px] font-medium uppercase tracking-wider text-slate-400">RFI Workflow</p>
        </div>
      </div>
      <nav className="flex-1 space-y-1 px-3">
        {items.map(({ to, label, icon: Icon }) => (
          <NavLink
            key={to}
            to={to}
            onClick={onNavigate}
            className={({ isActive }) =>
              `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                isActive
                  ? 'bg-teal-500/15 text-teal-300 ring-1 ring-inset ring-teal-500/30'
                  : 'text-slate-300 hover:bg-white/5 hover:text-white'
              }`
            }
          >
            <Icon size={18} />
            {label}
          </NavLink>
        ))}
      </nav>
      <div className="border-t border-white/10 p-4">
        <button
          onClick={() => {
            navigate('/profile');
            if (onNavigate) onNavigate();
          }}
          title="My profile"
          className="flex w-full items-center gap-3 rounded-lg px-1 py-1 text-left hover:bg-white/5"
        >
          <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-slateblue text-sm font-bold text-white">
            {displayName(user).charAt(0).toUpperCase()}
          </span>
          <span className="min-w-0 flex-1">
            <span className="block truncate text-sm font-semibold text-white">{displayName(user)}</span>
            <span className="block truncate text-xs text-slate-400">{ROLE_LABELS[role] || role} · My Profile</span>
          </span>
        </button>
        <div className="mt-2 flex justify-end">
          <button
            onClick={async () => {
              await logout();
              navigate('/login');
            }}
            title="Log out"
            className="rounded-lg p-2 text-slate-400 hover:bg-white/10 hover:text-white"
          >
            <LogOut size={18} />
          </button>
        </div>
      </div>
    </div>
  );
}

export default function Layout() {
  const [mobileOpen, setMobileOpen] = useState(false);
  const { user, role } = useAuth();
  const navigate = useNavigate();

  return (
    <div className="min-h-screen bg-ink">
      <Toaster position="top-right" toastOptions={{ duration: 4000 }} />
      {/* Desktop sidebar */}
      <aside className="fixed inset-y-0 left-0 z-40 hidden w-64 bg-navy lg:block">
        <SidebarContent />
      </aside>
      {/* Mobile sidebar */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden">
          <div className="absolute inset-0 bg-navy/60" onClick={() => setMobileOpen(false)} />
          <aside className="absolute inset-y-0 left-0 w-64 bg-navy">
            <button
              className="absolute right-3 top-4 rounded-lg p-2 text-slate-300 hover:bg-white/10"
              onClick={() => setMobileOpen(false)}
              aria-label="Close menu"
            >
              <X size={20} />
            </button>
            <SidebarContent onNavigate={() => setMobileOpen(false)} />
          </aside>
        </div>
      )}

      <div className="lg:pl-64">
        <header className="sticky top-0 z-30 flex h-16 items-center gap-3 border-b border-slate-200 bg-white/90 px-4 backdrop-blur sm:px-6">
          <button
            className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 lg:hidden"
            onClick={() => setMobileOpen(true)}
            aria-label="Open menu"
          >
            <Menu size={20} />
          </button>
          <div className="flex items-center gap-2 text-navy">
            <Route className="text-teal-600" size={22} />
            <span className="text-base font-bold tracking-tight sm:text-lg">RoadFlow</span>
            <span className="hidden text-sm font-normal text-slate-400 sm:inline">
              · RFI Workflow &amp; Layer-wise Progress
            </span>
          </div>
          <div className="ml-auto flex items-center gap-3">
            <span className="hidden items-center gap-1.5 rounded-full bg-teal-50 px-3 py-1 text-xs font-semibold text-teal-700 ring-1 ring-inset ring-teal-200 md:inline-flex">
              <ShieldCheck size={14} />
              {ROLE_LABELS[role] || role}
            </span>
            <span className="hidden text-sm font-medium text-slate-700 sm:block">
              {displayName(user)}
            </span>
            <button
              onClick={() => navigate('/profile')}
              title="My profile"
              className="flex h-9 w-9 items-center justify-center rounded-full bg-navy text-sm font-bold text-white hover:bg-slateblue"
            >
              {displayName(user).charAt(0).toUpperCase()}
            </button>
          </div>
        </header>
        <main className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
