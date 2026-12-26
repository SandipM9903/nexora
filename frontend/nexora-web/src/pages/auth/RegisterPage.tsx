import { useState, type FormEvent } from 'react';

import {
    Users,
    Layers3,
    ChartNoAxesCombined,
    ArrowRight,
    Sparkles,
    Sun,
    Moon,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';

import axios from 'axios';
import { registerUser } from '../../services/auth/authService';

import Button from '../../components/ui/Button';
import Input from '../../components/ui/Input';
import { useTheme } from '../../contexts/ThemeContext';

interface RegisterForm {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
    confirmPassword: string;
}

interface RegisterErrors {
    firstName?: string;
    lastName?: string;
    email?: string;
    password?: string;
    confirmPassword?: string;
}

const initialForm: RegisterForm = {
    firstName: '',
    lastName: '',
    email: '',
    password: '',
    confirmPassword: '',
};

export default function RegisterPage() {
    const { theme, toggleTheme } = useTheme();

    const [formData, setFormData] = useState<RegisterForm>(initialForm);
    const [errors, setErrors] = useState<RegisterErrors>({});
    const [successMessage, setSuccessMessage] = useState('');

    const [isSubmitting, setIsSubmitting] = useState(false);
    const [apiError, setApiError] = useState('');

    const navigate = useNavigate();

    const handleChange = (event: React.ChangeEvent<HTMLInputElement>) => {
        const { name, value } = event.target;

        setFormData((previous) => ({
            ...previous,
            [name]: value,
        }));

        // Clear the error for the field being edited.
        setErrors((previous) => ({
            ...previous,
            [name]: undefined,
        }));

        setSuccessMessage('');
    };

    const validateForm = (): boolean => {
        const newErrors: RegisterErrors = {};

        if (!formData.firstName.trim()) {
            newErrors.firstName = 'First name is required';
        }

        if (!formData.lastName.trim()) {
            newErrors.lastName = 'Last name is required';
        }

        const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

        if (!formData.email.trim()) {
            newErrors.email = 'Email is required';
        } else if (!emailPattern.test(formData.email.trim())) {
            newErrors.email = 'Please enter a valid email address';
        }

        if (!formData.password) {
            newErrors.password = 'Password is required';
        } else if (formData.password.length < 8) {
            newErrors.password = 'Password must contain at least 8 characters';
        }

        if (!formData.confirmPassword) {
            newErrors.confirmPassword = 'Please confirm your password';
        } else if (formData.password !== formData.confirmPassword) {
            newErrors.confirmPassword = 'Passwords do not match';
        }

        setErrors(newErrors);

        return Object.keys(newErrors).length === 0;
    };


    const handleRegister = async (
        event: FormEvent<HTMLFormElement>
    ) => {
        event.preventDefault();

        setSuccessMessage('');
        setApiError('');

        if (!validateForm()) {
            return;
        }

        try {
            setIsSubmitting(true);

            const response = await registerUser({
                firstName: formData.firstName.trim(),
                lastName: formData.lastName.trim(),
                email: formData.email.trim(),
                password: formData.password,
                confirmPassword: formData.confirmPassword,
            });

            if (response.success) {
                navigate('/verify-email', {
                    state: {
                        sessionToken: response.data.sessionToken,
                        email: response.data.user.email
                    }
                });
            }
        } catch (error) {
            if (axios.isAxiosError<{ message?: string }>(error)) {
                setApiError(
                    error.response?.data?.message ||
                    'Registration failed. Please try again.'
                );
            } else {
                setApiError('Something went wrong. Please try again.');
            }
        } finally {
            setIsSubmitting(false);
        }
    };


    return (
        <main className="min-h-screen bg-[var(--color-background)] lg:grid lg:grid-cols-2">

            {/* Left Branding Section */}
            <section className="relative hidden min-h-screen flex-col justify-between overflow-hidden bg-gradient-to-br from-[#171329] via-[#100e1d] to-[#09090f] p-12 lg:flex">

                <div className="absolute -bottom-40 -left-20 h-96 w-96 rounded-full bg-violet-600/20 blur-[100px]" />

                <div className="relative z-10">

                    <div className="flex items-center gap-3">
                        <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-violet-600">
                            <Sparkles className="text-white" size={25} />
                        </div>

                        <span className="text-2xl font-bold tracking-wide text-white">
                            NEXORA
                        </span>
                    </div>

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

                <p className="relative z-10 text-sm text-gray-500">
                    © 2026 NEXORA. All rights reserved.
                </p>

            </section>

            {/* Registration Form Section */}
            <section className="flex min-h-screen items-center justify-center px-6 py-12 sm:px-10 lg:px-16">

                <div className="w-full max-w-xl">

                    {/* Theme Switcher */}
                    <div className="mb-8 flex justify-end">

                        <button
                            type="button"
                            onClick={toggleTheme}
                            className="inline-flex items-center gap-2 rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-4 py-2.5 text-sm font-medium text-[var(--color-text-primary)] transition-all duration-200 hover:border-violet-500 hover:text-violet-500"
                        >
                            {theme === 'dark' ? (
                                <Sun size={17} />
                            ) : (
                                <Moon size={17} />
                            )}

                            {theme === 'dark' ? 'Light Mode' : 'Dark Mode'}
                        </button>

                    </div>

                    {/* Mobile Logo */}
                    <div className="mb-8 flex items-center gap-2 lg:hidden">
                        <Sparkles className="text-violet-500" size={28} />
                        <span className="text-2xl font-bold">NEXORA</span>
                    </div>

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
                    <form onSubmit={handleRegister} noValidate className="space-y-6">

                        <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">

                            <Input
                                label="First Name"
                                name="firstName"
                                placeholder="Enter first name"
                                autoComplete="given-name"
                                value={formData.firstName}
                                onChange={handleChange}
                                error={errors.firstName}
                            />

                            <Input
                                label="Last Name"
                                name="lastName"
                                placeholder="Enter last name"
                                autoComplete="family-name"
                                value={formData.lastName}
                                onChange={handleChange}
                                error={errors.lastName}
                            />

                        </div>

                        <Input
                            label="Work Email"
                            name="email"
                            type="email"
                            placeholder="name@company.com"
                            autoComplete="email"
                            value={formData.email}
                            onChange={handleChange}
                            error={errors.email}
                        />

                        <Input
                            label="Password"
                            name="password"
                            type="password"
                            placeholder="Create a password"
                            autoComplete="new-password"
                            value={formData.password}
                            onChange={handleChange}
                            error={errors.password}
                            hint="Use at least 8 characters."
                        />

                        <Input
                            label="Confirm Password"
                            name="confirmPassword"
                            type="password"
                            placeholder="Confirm your password"
                            autoComplete="new-password"
                            value={formData.confirmPassword}
                            onChange={handleChange}
                            error={errors.confirmPassword}
                        />

                        {/* Success Message */}
                        {successMessage && (
                            <div
                                role="status"
                                className="rounded-lg border border-green-500/30 bg-green-500/10 px-4 py-3 text-sm text-green-500"
                            >
                                {successMessage}
                            </div>
                        )}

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
            </section>

        </main>
    );
}

interface FeatureProps {
    icon: React.ReactNode;
    title: string;
    description: string;
}

function Feature({ icon, title, description }: FeatureProps) {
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
