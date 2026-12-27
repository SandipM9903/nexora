# NEXORA Learning Notes 4: Email Verification, OTP Hashing and React Router

**Date:** 26 December 2026  
**Project:** NEXORA  
**Module:** Identity Service and React authentication frontend  
**Backend:** Java 21, Spring Boot 4.2.0, Spring Security, Spring Data JPA, PostgreSQL, Flyway  
**Frontend:** React, TypeScript, Vite, React Router, Axios, Tailwind CSS

> These notes explain what we implemented, why each part is needed, and how the frontend and backend work together. They continue the earlier NEXORA notes.

---

# Part 1. The complete registration and email-verification flow

## 1. What are we trying to achieve?

After a user registers, NEXORA must prove that the user can access the email address they provided. We do this with a one-time password (OTP).

The flow is:

1. The user fills in the registration form in React.
2. React sends the registration request to the API Gateway.
3. The Gateway routes the request to Identity Service.
4. Identity Service validates the request and hashes the user's password.
5. The user is saved with `emailVerified = false` and `accountStatus = PENDING_VERIFICATION`.
6. The backend generates a six-digit OTP and a separate random session token.
7. The backend stores hashes of the OTP and session token, then emails the OTP to the user.
8. The registration response returns the user details and the original session token. It does not return the OTP.
9. React navigates to the verification page and carries the session token and email in router navigation state.
10. The user enters the OTP received by email.
11. React sends the session token and OTP to the verification endpoint.
12. The backend finds the session using the session-token hash, checks the OTP against its stored hash, and activates the account if valid.
13. React navigates the user to the login page.

```text
RegisterPage
    |
    | POST /api/v1/auth/register
    v
API Gateway
    |
    v
Identity Service
    |
    | Save pending user
    | Generate OTP + session token
    | Store hashes
    | Send OTP email
    v
Registration response: user + sessionToken
    |
    v
React Router navigation
    |
    v
VerifyEmailPage
    |
    | POST /api/v1/auth/verify-email
    | { sessionToken, otp }
    v
API Gateway
    |
    v
Identity Service
    |
    | Find session using token hash
    | Compare submitted OTP with stored OTP hash
    | Check expiry and attempt limit
    v
Activate user account
    |
    v
React navigates to Login
```

**Important:** the OTP and session token are two different values with two different jobs.

| Value | Purpose | Where it goes |
|---|---|---|
| OTP | Proves access to the email inbox | Sent to the user's email; entered on verification page |
| Session token | Identifies and authorizes access to one verification session | Returned to React and sent with the OTP |

The session token is not a login JWT. It is a temporary credential for the email-verification operation only.

---

# Part 2. How OTP hashing works in the backend

## 2. Hashing is not encryption

**Encryption** is designed to be reversible when the correct decryption key is available.

**Hashing** is designed to be one-way. The application does not decrypt a hash to recover the original password or OTP.

For password and OTP verification, the backend does not need to recover the original value. It needs to check whether the submitted value matches the value that was originally stored.

## 3. How BCrypt stores the OTP

NEXORA currently uses Spring Security's `PasswordEncoder`, configured with BCrypt:

```java
@Configuration
public class PasswordConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
```

The number `12` is the BCrypt work factor. It controls how computationally expensive hashing is.

When a new verification session is created:

```java
String otp = tokenGenerator.generateOtp();

String otpHash = passwordEncoder.encode(otp);
```

For example, imagine the generated OTP is:

```text
OTP: 482193
```

The backend does not save `482193` in the database. It saves the result of:

```java
passwordEncoder.encode("482193");
```

The database column `otp_hash` stores the encoded BCrypt value.

### Why do two hashes of the same OTP look different?

BCrypt generates a random salt for each encoding operation.

Conceptually:

```java
String hash1 = passwordEncoder.encode("482193");
String hash2 = passwordEncoder.encode("482193");
```

`hash1` and `hash2` will normally be different because each encoding uses a new random salt.

This is intentional. It makes precomputed hash attacks less useful.

The salt and work-factor information are included in the encoded BCrypt string. The application does not need to store a separate salt column.

## 4. How does the backend verify the entered OTP?

Suppose the user receives `482193` by email and enters it in React.

React sends:

```json
{
  "sessionToken": "the-original-session-token",
  "otp": "482193"
}
```

The backend loads the stored `otp_hash` and executes:

```java
boolean otpMatches =
        passwordEncoder.matches(
                otp,
                session.getOtpHash()
        );
```

The two arguments are:

- First argument: the raw OTP submitted by the user.
- Second argument: the stored BCrypt hash from the database.

BCrypt reads the salt and work-factor information from the stored hash, hashes the submitted OTP using those parameters, and checks whether the result matches.

The result is a boolean:

- `true`: the entered OTP matches.
- `false`: the entered OTP does not match.

**We do not compare two newly generated BCrypt strings using `equals()`.** Because BCrypt uses a random salt, encoding the same OTP again creates a different encoded string. Use `matches(rawValue, storedHash)`.

## 5. Why don't we decrypt the stored OTP hash?

Because we do not need the original OTP to perform verification.

The backend only needs to answer this question:

> Does the OTP submitted by the user match the OTP represented by the stored hash?

The `matches()` method answers that question without decrypting anything.

## 6. Why does NEXORA use BCrypt for the OTP but SHA-256 for the session token?

The OTP and session token have very different levels of randomness.

| Property | OTP | Session token |
|---|---|---|
| Example | `482193` | 64 hexadecimal characters |
| Randomness | Six decimal digits, about one million possibilities | 32 random bytes, 256 bits of entropy |
| Guessing space | Small | Extremely large |
| Hash used currently | BCrypt | SHA-256 |
| Reason | Slow verification makes offline guessing more expensive | High-entropy random tokens can be safely stored as a fast SHA-256 digest |

The session token is generated using `SecureRandom`:

```java
private static final int SESSION_TOKEN_BYTES = 32;

public String generateSessionToken() {
    byte[] randomBytes = new byte[SESSION_TOKEN_BYTES];
    secureRandom.nextBytes(randomBytes);
    return HexFormat.of().formatHex(randomBytes);
}
```

Thirty-two bytes contain 256 random bits. Hexadecimal encoding represents each byte using two characters, so the result is 64 characters long.

The backend hashes the session token with SHA-256:

```java
public String hashSessionToken(String sessionToken) {
    try {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        byte[] hashBytes = digest.digest(
                sessionToken.getBytes(StandardCharsets.UTF_8)
        );

        return HexFormat.of().formatHex(hashBytes);

    } catch (NoSuchAlgorithmException ex) {
        throw new IllegalStateException(
                "SHA-256 algorithm is not available", ex
        );
    }
}
```

SHA-256 is deterministic: the same input produces the same digest. That lets the backend hash the token received from React and look up the matching database row.

A high-entropy 256-bit random token is not realistically guessable. A fast hash is therefore appropriate for storing its verifier.

## 7. How the session-token lookup works

When creating the session:

```java
String sessionToken = tokenGenerator.generateSessionToken();

String sessionTokenHash =
        tokenGenerator.hashSessionToken(sessionToken);
```

The database stores `sessionTokenHash`, not the original `sessionToken`.

The original token is returned to React once in the registration response.

When React later submits the token:

```java
String tokenHash =
        tokenGenerator.hashSessionToken(sessionToken);
```

The backend uses the digest to find the session:

```java
EmailVerificationSession session =
        sessionRepository
                .findBySessionTokenHashForUpdate(tokenHash)
                .orElse(null);
```

Because SHA-256 is deterministic, hashing the same original token again produces the same digest. The database can therefore find the corresponding session without storing the original secret.

```text
When session is created:

Original session token
        |
        v
     SHA-256
        |
        v
Store digest in database


When user verifies:

Token received from React
        |
        v
     SHA-256
        |
        v
Find matching digest in database
```

## 8. Important security limitation of a six-digit OTP

A six-digit OTP has only one million possible values. BCrypt makes each offline guess more expensive, but it does not make a six-digit OTP high entropy.

If an attacker obtains the database, they could attempt guesses against the stored OTP hash. Before production, we should consider using a keyed HMAC-SHA-256 verifier for OTPs, with the key held outside the database in a secret manager or secure environment configuration.

We must also retain:
- Short OTP expiry. NEXORA currently uses five minutes.
- A strict failed-attempt limit. NEXORA currently allows five failed attempts.
- Rate limiting and resend cooldowns.
- No logging of OTPs or raw session tokens.

Do not confuse the BCrypt work factor with the OTP expiry or attempt limit. They solve different security problems.

---

# Part 3. Backend verification transaction and database protection

## 9. Why is verification performed in a transaction?

The verification operation changes more than one database record:

- The verification session is marked as verified.
- The user's email-verification flag is changed.
- The user's account status changes to `ACTIVE`.

These changes should succeed or fail together.

The transaction service uses:

```java
@Transactional
public VerificationResult verify(
        String sessionToken,
        String otp
) {
    // verification logic
}
```

Spring manages the transaction around this method. If the method completes normally, its managed changes are committed. If an uncaught exception causes rollback under the configured transaction rules, the changes are rolled back.

## 10. Why use a pessimistic write lock?

The repository has a query similar to:

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("""
       SELECT s
       FROM EmailVerificationSession s
       WHERE s.sessionTokenHash = :tokenHash
       """)
Optional<EmailVerificationSession> findBySessionTokenHashForUpdate(
        @Param("tokenHash") String tokenHash
);
```

A pessimistic write lock locks the selected database row for the transaction.

This helps prevent two concurrent requests from simultaneously reading the same attempt count and both updating it in conflicting ways.

For example, if two incorrect OTP submissions arrive at nearly the same time, the lock makes one transaction wait for the other to finish before it can lock and update that session row.

It does not lock the entire database. It protects the selected row.

## 11. Verification checks and their order

The transaction service follows this broad order:

1. Hash the submitted session token.
2. Find and lock the matching session.
3. Reject an unknown session.
4. Reject an already verified or invalidated session as appropriate.
5. Check expiry.
6. Check the failed-attempt limit.
7. Check the user's current email and account status.
8. Compare the entered OTP using `passwordEncoder.matches()`.
9. If wrong, increment the failed-attempt counter and invalidate after the limit.
10. If correct, mark the session verified and activate the user.

The domain methods keep state changes explicit:

```java
session.markVerified();
session.getUser().activateAccount();
```

`activateAccount()` sets:

```java
this.emailVerified = true;
this.accountStatus = AccountStatus.ACTIVE;
```

The session token and OTP are not stored in plain text in the database.

---

# Part 4. React Router: useNavigate and useLocation

## 12. Why do we need React Router?

A React application is commonly a single-page application (SPA). The browser loads the application shell, and React changes which page component is displayed as the user navigates.

React Router maps URL paths to React components. It also provides hooks that let components navigate and read information about the current route.

We use it for the authentication journey:

```text
/register
    |
    | registration succeeds
    v
/verify-email
    |
    | OTP verification succeeds
    v
/login
```

## 13. BrowserRouter

`BrowserRouter` enables browser-based routing and makes router context available to the components below it.

In `main.tsx`:

```tsx
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';

import App from './App';
import { ThemeProvider } from './contexts/ThemeContext';
import './index.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <ThemeProvider>
        <App />
      </ThemeProvider>
    </BrowserRouter>
  </StrictMode>
);
```

`BrowserRouter` wraps `App`, so pages rendered by `App` can use `useNavigate()` and `useLocation()`.

A component that calls these hooks must be rendered inside a router. Otherwise, React Router cannot find the routing context and will throw an error.

## 14. Routes and Route

In `App.tsx`:

```tsx
import { Routes, Route, Navigate } from 'react-router-dom';

import RegisterPage from './pages/auth/RegisterPage';
import VerifyEmailPage from './pages/auth/VerifyEmailPage';

function App() {
  return (
    <Routes>
      <Route
        path="/"
        element={<Navigate to="/register" replace />}
      />

      <Route
        path="/register"
        element={<RegisterPage />}
      />

      <Route
        path="/verify-email"
        element={<VerifyEmailPage />}
      />

      <Route
        path="/login"
        element={<div>Login page coming soon.</div>}
      />
    </Routes>
  );
}

export default App;
```

- `Routes` chooses the matching route.
- `Route` connects a URL path to a component.
- `element` is the React element rendered for that path.
- `Navigate` redirects the root path to `/register`.
- `replace` replaces the current history entry rather than adding another one for the redirect.

The login route is currently a placeholder until the real login page is built.

## 15. What is useNavigate()?

`useNavigate` is a React Router hook that gives a component a `navigate` function.

It is used when the application must navigate after some event or operation, such as:
- Registration succeeds.
- OTP verification succeeds.
- A user clicks a button.
- A user must be redirected after an authorization check.

Import it:

```tsx
import { useNavigate } from 'react-router-dom';
```

Call it at the top level of the component:

```tsx
const navigate = useNavigate();
```

`navigate` is now a function that can be called from an event handler or another appropriate callback.

### Example: navigate after registration

```tsx
const response = await registerUser(request);

if (response.success) {
  navigate('/verify-email', {
    state: {
      sessionToken: response.data.sessionToken,
      email: response.data.user.email
    }
  });
}
```

### What is happening here?

- `'/verify-email'` is the destination path.
- `state` is an optional object containing information to pass to the destination route.
- `sessionToken` is the temporary verification-session token returned by the backend.
- `email` is included so the verification page can tell the user which email address is being verified.

**Why not just use `window.location.href`?**

`window.location.href` performs a browser navigation and normally reloads the page. React Router's `navigate()` performs client-side navigation within the SPA, so the app does not need a full page reload.

## 16. What is useLocation()?

`useLocation` is a React Router hook that gives a component information about the current location.

The returned location object includes properties such as:
- `pathname`: the current URL path.
- `search`: the query-string portion.
- `hash`: the URL hash.
- `state`: navigation state passed when navigating to this location.
- `key`: an identifier for the location entry.

In `VerifyEmailPage.tsx`:

```tsx
import { useLocation } from 'react-router-dom';

const location = useLocation();

const sessionToken = location.state?.sessionToken;
const email = location.state?.email;
```

### How does this connect to useNavigate?

Think of these two hooks as the sending and receiving sides of navigation state:

| Hook | Job in our flow |
|---|---|
| `useNavigate()` | Sends the user to `/verify-email` and attaches navigation state |
| `useLocation()` | Reads the current route and the state attached to it |

The data flow is:

```text
RegisterPage
    |
    | navigate('/verify-email', {
    |   state: { sessionToken, email }
    | })
    v
React Router
    |
    v
VerifyEmailPage
    |
    | const location = useLocation()
    | location.state.sessionToken
    | location.state.email
    v
Use values to submit OTP verification
```

### Why use optional chaining (`?.`)?

This:

```tsx
const sessionToken = location.state?.sessionToken;
```

means: if `location.state` exists, read its `sessionToken` property. If `location.state` is null or undefined, return undefined instead of throwing an error.

A user might open `/verify-email` directly in a new tab. In that case, the page may not have the navigation state from registration.

The page must handle this situation:

```tsx
if (!sessionToken) {
  // Show an explanation and provide a way back to registration.
}
```

### Is navigation state permanent?

No. React Router navigation state is not a durable database or long-term storage mechanism. It may be lost when the user reloads the page or opens the verification route directly.

For our current flow, it is a convenient way to pass the short-lived verification token from registration to the next page without putting it in the URL.

The token should not be put in a query string because URLs can appear in browser history, logs, analytics and referrer data.

A future recovery/resend flow can handle a lost verification session. We should decide deliberately whether any temporary persistence is needed rather than automatically putting this token in localStorage.

## 17. React hook rules

`useNavigate()` and `useLocation()` are hooks.

Hooks must be called:
- At the top level of a React function component, or
- At the top level of a custom React hook.

Do not call hooks inside `if` statements, loops, event handlers or nested ordinary functions.

Correct:

```tsx
function VerifyEmailPage() {
  const navigate = useNavigate();
  const location = useLocation();

  // Component logic...
}
```

Incorrect:

```tsx
function VerifyEmailPage() {
  if (someCondition) {
    const navigate = useNavigate(); // Do not call a hook here
  }
}
```

React relies on hooks being called in a consistent order on every render.

---

# Part 5. OTP verification page in React

## 18. Why useState for the OTP?

React needs to know what the user has typed so that it can:
- Display the current OTP value.
- Validate its length.
- Enable or disable the Verify button.
- Submit the value to the backend.

We use:

```tsx
const [otp, setOtp] = useState('');
```

`otp` is the current state value. `setOtp` updates it and schedules a React render.

This is a controlled input because the displayed input value comes from React state.

## 19. Restricting input to six digits

```tsx
<input
  value={otp}
  onChange={(event) => {
    setOtp(
      event.target.value
        .replace(/\D/g, '')
        .slice(0, 6)
    );
  }}
  inputMode="numeric"
  autoComplete="one-time-code"
  maxLength={6}
/>
```

Explanation:

- `event` is the input change event.
- `event.target` is the input element.
- `event.target.value` is what the user entered.
- `/\D/g` matches every non-digit character.
- `replace(/\D/g, '')` removes non-digits.
- `slice(0, 6)` keeps at most six characters.
- `inputMode="numeric"` hints that a numeric keyboard is appropriate on mobile.
- `autoComplete="one-time-code"` hints that this is an OTP field.
- `maxLength={6}` limits normal text entry to six characters.

The backend must still validate the OTP. Frontend validation improves the experience but is not a security boundary.

## 20. Loading and error state

The page uses state such as:

```tsx
const [isSubmitting, setIsSubmitting] = useState(false);
const [error, setError] = useState('');
```

`isSubmitting` controls the loading state and prevents repeated submissions while the request is running.

`error` stores a message that the page can display.

The Verify button can be disabled when the OTP is incomplete or the request is in progress:

```tsx
disabled={otp.length !== 6 || isSubmitting}
```

---

# Part 6. Frontend API service and asynchronous requests

## 21. VerifyEmailRequest TypeScript interface

In `src/services/auth/authService.ts`:

```ts
export interface VerifyEmailRequest {
  sessionToken: string;
  otp: string;
}
```

This describes the JSON body React sends to the backend.

It is conceptually similar to a Java request DTO, but a TypeScript interface is a compile-time type description. It does not perform runtime validation.

## 22. verifyEmail API method

```ts
export const verifyEmail = async (
  request: VerifyEmailRequest
): Promise<ApiResponse<string>> => {
  const response = await apiClient.post<ApiResponse<string>>(
    '/api/v1/auth/verify-email',
    request
  );

  return response.data;
};
```

The API Gateway base URL is already configured in `apiClient.ts`, so this method only needs the relative endpoint.

The generic parameter `ApiResponse<string>` tells TypeScript that the API response's `data` property is a string. Our backend serializes `VerificationResult` enum values such as `VERIFIED` as strings.

## 23. What are Promise, async and await?

An HTTP request takes time. The result is not immediately available.

A **Promise** represents a value that may become available later, or an error if the operation fails.

`async` marks a function as asynchronous. An async function returns a Promise.

`await` pauses the async function until the Promise settles. It does not block the browser's entire JavaScript thread.

Example:

```tsx
const response = await verifyEmail({
  sessionToken,
  otp
});
```

The code after `await` runs when the request completes successfully. If the request rejects, control moves to `catch`.

## 24. try, catch and finally

```tsx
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
```

- `try`: contains the operation that may fail.
- `catch`: handles a rejected request or another thrown error.
- `finally`: runs after success or failure. We use it to turn off the loading state.

`axios.isAxiosError()` helps identify Axios errors. `error.response?.data?.message` safely attempts to read the message from an HTTP error response.

### Why navigate only after successful verification?

The backend is the authority on whether the OTP is valid. React must not activate the account or navigate to the success destination merely because six digits were entered.

The backend response determines whether verification succeeded.

---

# Part 7. Registration response types

## 25. RegistrationResult

The registration endpoint returns a wrapper response whose `data` contains both the user and the session token.

The intended shape is:

```text
ApiResponse
└── data
    ├── user
    │   ├── id
    │   ├── email
    │   ├── firstName
    │   ├── lastName
    │   ├── accountStatus
    │   └── createdAt
    └── sessionToken
```

TypeScript interfaces:

```ts
export interface RegisteredUser {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  accountStatus: string;
  createdAt: string;
}

export interface RegistrationResult {
  user: RegisteredUser;
  sessionToken: string;
}
```

Registration API return type:

```ts
Promise<ApiResponse<RegistrationResult>>
```

This matters because the frontend must access the token and email at the correct nested paths:

```tsx
response.data.sessionToken
response.data.user.email
```

If the frontend interface does not match the backend JSON structure, TypeScript may either report errors or allow incorrect assumptions about the response.

---

# Part 8. Verification result mapping

## 26. Backend verification results

The backend uses this enum:

```java
public enum VerificationResult {
    VERIFIED,
    INVALID_OTP,
    MAX_ATTEMPTS_EXCEEDED,
    SESSION_EXPIRED,
    SESSION_INVALID,
    ALREADY_VERIFIED
}
```

Current response behavior:

| Result | HTTP status | Meaning |
|---|---:|---|
| `VERIFIED` | 200 OK | Email has just been verified |
| `ALREADY_VERIFIED` | 200 OK | Email was already verified |
| `INVALID_OTP` | 400 Bad Request | OTP does not match |
| `SESSION_INVALID` | 400 Bad Request | Session is invalid |
| `MAX_ATTEMPTS_EXCEEDED` | 429 Too Many Requests | Failed-attempt limit reached |
| `SESSION_EXPIRED` | 410 Gone | Verification session expired |

The current frontend navigates only when `success` is true and `data === 'VERIFIED'`.

One API design detail to revisit: the backend currently returns `success=false` for `ALREADY_VERIFIED`, even though the HTTP status is 200. We can later decide whether an already-verified account should be treated as a successful idempotent outcome.

---

# Part 9. Files and responsibilities

## 27. Frontend files

| File | Responsibility |
|---|---|
| `src/main.tsx` | Application entry point; wraps app with `BrowserRouter` and `ThemeProvider` |
| `src/App.tsx` | Defines application routes |
| `src/pages/auth/RegisterPage.tsx` | Registration form and post-registration navigation |
| `src/pages/auth/VerifyEmailPage.tsx` | OTP input, verification state and API submission |
| `src/services/api/apiClient.ts` | Shared Axios configuration |
| `src/services/auth/authService.ts` | Registration and email-verification API operations |

## 28. Backend files involved

| File | Responsibility |
|---|---|
| `PasswordConfig.java` | Provides the BCrypt `PasswordEncoder` bean |
| `VerificationTokenGenerator.java` | Generates OTP/session token and hashes the session token |
| `EmailVerificationService.java` | Creates sessions, stores hashes and sends the OTP email |
| `EmailVerificationTransactionService.java` | Verifies OTP and updates session/user state transactionally |
| `EmailVerificationSessionRepository.java` | Loads and locks verification sessions |
| `EmailVerificationSession.java` | Holds verification-session state and domain methods |
| `VerificationResult.java` | Represents verification outcomes |
| `AuthController.java` | Exposes registration and verification HTTP endpoints |
| `VerifyEmailRequest.java` | Validates the verification request body |

---

# Part 10. Important design and security lessons

## 29. Frontend validation is not backend security

React can restrict the OTP field to six digits, but an attacker can bypass the UI and call the API directly.

Therefore:
- React validation is for usability.
- Jakarta Bean Validation checks the incoming request.
- The service checks session state, expiry and attempt count.
- BCrypt checks the OTP.
- Database constraints and transaction locks protect persisted state.

Every important rule must be enforced on the backend.

## 30. Do not expose secrets

- Never return the OTP in the API response.
- Never store the raw OTP in the database.
- Never store the raw session token in the database.
- Do not log OTPs or session tokens.
- Do not put the session token in a URL.
- Keep email SMTP credentials and database passwords out of source control.

## 31. Future production improvements

The current implementation is a learning-stage working flow. Before production, revisit:
- HMAC-based OTP verifier using a server-held secret.
- Rate limiting by account, IP and verification session.
- Resend cooldown and concurrency control.
- Transactional outbox or another reliable email-delivery design.
- Consistent API behavior for `ALREADY_VERIFIED`.
- Recovery behavior if navigation state is lost.
- Security logging that records outcomes without recording secrets.

---

# Part 11. What to verify manually

Automated tests are intentionally deferred until the dedicated testing phase. For now, use manual verification.

1. Register a fresh email address through the React page.
2. Confirm the browser navigates to `/verify-email`.
3. Confirm the correct email is displayed.
4. Check that the OTP arrives in the inbox.
5. Enter the correct OTP.
6. Confirm the API returns `VERIFIED`.
7. Confirm the UI navigates to `/login`.
8. Check PostgreSQL: `email_verified` should be `true` and `account_status` should be `ACTIVE`.
9. Try an incorrect OTP and confirm the failed-attempt count increases.
10. Try an expired or invalid session and confirm it is rejected.

Do not repeatedly test against an account/session that has already been consumed. Use a fresh registration session for the successful path.

---

# Part 12. Today's learning recap

| Concept | What it does in NEXORA |
|---|---|
| Hashing | Stores a verifier instead of the raw OTP or session token |
| BCrypt `encode()` | Creates a salted, deliberately expensive OTP hash |
| BCrypt `matches()` | Checks a submitted OTP against its stored hash |
| SHA-256 | Creates a deterministic digest for the high-entropy session token |
| `SecureRandom` | Generates unpredictable OTP and session-token values |
| `@Transactional` | Makes verification state changes part of a transaction |
| Pessimistic write lock | Serializes concurrent updates to one verification-session row |
| TypeScript interface | Describes the expected API request/response shape |
| Generic `ApiResponse<T>` | Reuses one response wrapper for different payload types |
| `BrowserRouter` | Enables client-side URL routing |
| `Routes` and `Route` | Map URL paths to React page components |
| `useNavigate()` | Programmatically moves to another route and can attach navigation state |
| `useLocation()` | Reads current route information and navigation state |
| Optional chaining `?.` | Safely reads a property when an earlier value may be absent |
| `useState()` | Stores OTP, loading and error state in the component |
| Controlled input | Keeps the input value synchronized with React state |
| Axios | Sends HTTP requests to the API Gateway |
| `async/await` | Handles the asynchronous API result |
| `try/catch/finally` | Handles request errors and resets loading state |

## Next implementation steps

1. Complete a manual browser-based end-to-end verification run.
2. Build the real Login page and login API integration.
3. Explain the login-related React and backend concepts before implementing them.
4. Implement resend OTP and its cooldown/attempt behavior.
5. Later, revisit production hardening.
6. Add automated tests at the end, as planned.

---

## Learning method for all future NEXORA steps

Before every implementation:
1. Explain the small set of concepts needed for that step.
2. Explain why those concepts are needed in this feature.
3. Implement one focused change.
4. Explain the execution flow and connect it to the backend where useful.
5. Ask for the user's run/compile result before proceeding.

Do not overload a single session with too many new concepts. Keep these notes cumulative and preserve earlier material when adding future sections.
