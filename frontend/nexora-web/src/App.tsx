
import { Routes, Route, Navigate } from 'react-router-dom';

import RegisterPage from './pages/auth/RegisterPage';
import VerifyEmailPage from './pages/auth/VerifyEmailPage';

function App() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/register" replace />} />

      <Route path="/register" element={<RegisterPage />} />

      <Route path="/verify-email" element={<VerifyEmailPage />} />

      {/* Temporary until we build LoginPage */}
      <Route
        path="/login"
        element={<div>Login page coming soon.</div>}
      />
    </Routes>
  );
}

export default App;
