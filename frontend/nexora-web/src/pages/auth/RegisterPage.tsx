
import {
  Users,
  Layers3,
  ChartNoAxesCombined,
  ArrowRight,
  Sparkles,
  Sun,
  Moon,
} from 'lucide-react';

import Button from '../../components/ui/Button';
import Input from '../../components/ui/Input';
import { useTheme } from '../../contexts/ThemeContext';

export default function RegisterPage() {
  const { theme, toggleTheme } = useTheme();

  const handleRegister = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();

    // API integration will be implemented later.
    console.log('Registration form submitted');
  };

  return (
    <main className="min-h-screen bg-[var(--color-background)] lg:grid lg:grid-cols-2">

      {/* Left Branding Section */}
      <section className="relative hidden min-h-screen flex-col justify-between overflow-hidden bg-gradient-to-br from-[#171329] via-[#100e1d] to-[#09090f] p-12 lg:flex">

        {/* Background Glow */}
        <div className="absolute -bottom-40 -left-20 h-96 w-96 rounded-full bg-violet-600/20 blur-[100px]" />

        <div className="relative z-10">

          {/* Brand Logo */}
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-violet-600">
              <Sparkles className="text-white" size={25} />
            </div>

            <span className="text-2xl font-bold tracking-wide text-white">
              NEXORA
            </span>
          </div>

          {/* Branding Content */}
          <div className="mt-28 max-w-lg">

            <span className="rounded-full border border-violet-400/30 bg-violet-500/10 px-4 py-2 text-sm font-medium text-violet-300">
              Enterprise Platform
            </span>

            <h1 className="mt-8 text-5xl font-bold leading-tight text-white">
              Build, Manage and Scale Your Workforce
            </h1>

            <p className="mt-6 text-lg leading-8 text-gray-400">
              A unified multi-tenant platform for projects,
              people, performance and operations.
            </p>

          </div>

          {/* Features */}
          <div className="mt-16 space-y-8">

            <Feature
              icon={<Users size={22} />}
              title="Multi-Tenant Architecture"
              description="Secure and scalable for multiple organizations."
            />

            <Feature
              icon={<Layers3 size={22} />}
              title="Project & Task Management"
              description="Plan, track and deliver work with speed."
            />

            <Feature
              icon={<ChartNoAxesCombined size={22} />}
              title="People & Performance"
              description="Manage teams and drive productivity."
            />

          </div>
        </div>

        {/* Footer */}
        <p className="relative z-10 text-sm text-gray-500">
          © 2026 NEXORA. All rights reserved.
        </p>

      </section>

      {/* Registration Form Section */}
      <section className="flex min-h-screen flex-col px-6 py-6 sm:px-10 lg:px-12 lg:py-8">

        {/* Top Bar: Mobile Logo & Theme Switcher */}
        <div className="mb-8 flex items-center justify-between lg:mb-6 lg:justify-end">

          {/* Mobile Logo */}
          <div className="flex items-center gap-2 lg:hidden">
            <Sparkles className="text-violet-500" size={28} />

            <span className="text-2xl font-bold">
              NEXORA
            </span>
          </div>

          <button
            type="button"
            onClick={toggleTheme}
            aria-label={`Switch to ${theme === 'dark' ? 'light' : 'dark'} mode`}
            className="
              flex items-center gap-2 rounded-lg
              border border-[var(--color-border)]
              bg-[var(--color-surface)]
              px-4 py-2
              text-sm font-medium
              text-[var(--color-text-primary)]
              transition-all duration-200
              hover:opacity-80
            "
          >
            {theme === 'dark' ? (
              <Sun size={17} />
            ) : (
              <Moon size={17} />
            )}

            {theme === 'dark' ? 'Light Mode' : 'Dark Mode'}
          </button>

        </div>

        <div className="flex flex-1 items-center justify-center pb-6 lg:px-4">
        <div className="w-full max-w-xl">

          {/* Heading */}
          <div className="mb-10">

            <h2 className="text-3xl font-bold tracking-tight">
              Create your NEXORA account
            </h2>

            <p className="mt-3 text-[var(--color-text-secondary)]">
              Get started with your organization in minutes.
            </p>

          </div>

          {/* Registration Form */}
          <form onSubmit={handleRegister} className="space-y-6">

            {/* First Name and Last Name */}
            <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">

              <Input
                label="First Name"
                name="firstName"
                placeholder="Enter first name"
                autoComplete="given-name"
                required
              />

              <Input
                label="Last Name"
                name="lastName"
                placeholder="Enter last name"
                autoComplete="family-name"
                required
              />

            </div>

            {/* Email */}
            <Input
              label="Work Email"
              name="email"
              type="email"
              placeholder="name@company.com"
              autoComplete="email"
              required
            />

            {/* Password */}
            <Input
              label="Password"
              name="password"
              type="password"
              placeholder="Create a password"
              autoComplete="new-password"
              minLength={8}
              required
              hint="Use at least 8 characters."
            />

            {/* Confirm Password */}
            <Input
              label="Confirm Password"
              name="confirmPassword"
              type="password"
              placeholder="Confirm your password"
              autoComplete="new-password"
              required
            />

            {/* Submit */}
            <Button type="submit" fullWidth>
              Create Account
              <ArrowRight size={18} />
            </Button>

          </form>

          {/* Login Link */}
          <p className="mt-8 text-center text-sm text-[var(--color-text-secondary)]">

            Already have an account?{' '}

            <a
              href="/login"
              className="font-semibold text-violet-500 hover:text-violet-400"
            >
              Sign in
            </a>

          </p>

          {/* Legal Footer */}
          <p className="mt-10 text-center text-xs text-[var(--color-text-muted)]">
            By creating an account, you agree to our Terms of Service
            and Privacy Policy.
          </p>

        </div>
        </div>
      </section>

    </main>
  );
}

interface FeatureProps {
  icon: React.ReactNode;
  title: string;
  description: string;
}

function Feature({
  icon,
  title,
  description,
}: FeatureProps) {
  return (
    <div className="flex items-center gap-5">

      <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border border-violet-500/20 bg-violet-500/10 text-violet-400">
        {icon}
      </div>

      <div>
        <h3 className="font-semibold text-white">
          {title}
        </h3>

        <p className="mt-1 text-sm text-gray-400">
          {description}
        </p>
      </div>

    </div>
  );
}
