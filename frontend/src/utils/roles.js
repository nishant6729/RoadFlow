import { HardHat, Briefcase, User, ShieldCheck } from 'lucide-react';

/**
 * The four RoadFlow roles, shared by the login and registration screens.
 * `value` is the exact role string sent to the backend.
 */
export const ROLE_CARDS = [
  {
    value: 'CONTRACTOR',
    label: 'Contractor',
    icon: HardHat,
    description: 'Raise RFIs and track inspections for your stretches.',
  },
  {
    value: 'ENGINEER',
    label: 'Engineer',
    icon: User,
    description: 'Schedule inspections and approve or reject RFIs.',
  },
  {
    value: 'PROJECT_MANAGER',
    label: 'Project Manager',
    icon: Briefcase,
    description: 'Monitor layer-wise progress, delays and stuck stretches.',
  },
  {
    value: 'ADMIN',
    label: 'Admin',
    icon: ShieldCheck,
    description: 'Manage users, packages and platform configuration.',
  },
];

export const ROLE_VALUES = ROLE_CARDS.map((r) => r.value);

export function roleCard(value) {
  return ROLE_CARDS.find((r) => r.value === value) || null;
}
