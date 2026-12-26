
import { useState, type FormEvent } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { ShieldCheck, ArrowRight } from 'lucide-react';
import axios from 'axios';
import { verifyEmail } from '../../services/auth/authService';

export default function VerifyEmailPage() {

    const location = useLocation();
    const navigate = useNavigate();

    const sessionToken = location.state?.sessionToken;
    const email = location.state?.email;

    const [otp, setOtp] = useState('');

    const [isSubmitting, setIsSubmitting] = useState(false);
    const [error, setError] = useState('');

    if (!sessionToken) {
        return (
            <div className="flex min-h-screen items-center justify-center">
                <div className="text-center">
                    <h2 className="text-xl font-semibold">
                        Verification session not found
                    </h2>

                    <button
                        onClick={() => navigate('/register')}
                        className="mt-4 text-violet-500"
                    >
                        Back to Registration
                    </button>
                </div>
            </div>
        );
    }


    const handleVerify = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();

        setError('');
        setIsSubmitting(true);

        try {
            const response = await verifyEmail({
                sessionToken,
                otp
            });

            if (response.success && response.data === 'VERIFIED') {
                navigate('/login', {
                    state: {
                        message: 'Email verified successfully. You can now sign in.'
                    }
                });
            } else {
                setError(response.message || 'Email verification failed.');
            }

        } catch (error) {

            if (axios.isAxiosError<{ message?: string }>(error)) {
                setError(
                    error.response?.data?.message ||
                    'Verification failed. Please try again.'
                );
            } else {
                setError('Something went wrong. Please try again.');
            }

        } finally {
            setIsSubmitting(false);
        }
    };


    return (
        <main className="flex min-h-screen items-center justify-center bg-[var(--color-background)] px-6">

            <div className="w-full max-w-md rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] p-8 shadow-xl">

                <div className="mb-6 flex justify-center">
                    <div className="rounded-2xl bg-violet-500/10 p-4 text-violet-500">
                        <ShieldCheck size={36} />
                    </div>
                </div>

                <div className="mb-8 text-center">
                    <h1 className="text-2xl font-bold">
                        Verify Your Email
                    </h1>

                    <p className="mt-3 text-sm text-[var(--color-text-secondary)]">
                        Enter the six-digit verification code sent to
                    </p>

                    <p className="mt-2 font-semibold text-violet-500">
                        {email}
                    </p>
                </div>

                <form onSubmit={handleVerify} className="space-y-6">

                    <div>
                        <label className="mb-2 block text-sm font-medium">
                            Verification Code
                        </label>

                        <input
                            type="text"
                            inputMode="numeric"
                            autoComplete="one-time-code"
                            maxLength={6}
                            value={otp}
                            onChange={(event) => {
                                setOtp(
                                    event.target.value
                                        .replace(/\D/g, '')
                                        .slice(0, 6)
                                );
                                setError('');
                            }}
                            placeholder="Enter 6-digit OTP"
                            className="w-full rounded-lg border border-[var(--color-border)] bg-transparent px-4 py-3 text-center text-xl tracking-[0.5em] outline-none focus:border-violet-500"
                        />

                        {error && (
                            <p className="mt-2 text-sm text-red-500">
                                {error}
                            </p>
                        )}
                    </div>

                    <button
                        type="submit"
                        disabled={otp.length !== 6 || isSubmitting}
                        className="flex w-full items-center justify-center gap-2 rounded-lg bg-violet-600 px-5 py-3 font-semibold text-white transition hover:bg-violet-700 disabled:cursor-not-allowed disabled:opacity-50"
                    >
                        {isSubmitting ? 'Verifying...' : 'Verify Email'}
                        {!isSubmitting && <ArrowRight size={18} />}
                    </button>

                </form>

            </div>
        </main>
    );
}
