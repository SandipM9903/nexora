# NEXORA Frontend Learning Notes

## 1. Project overview

NEXORA's frontend uses React, TypeScript, Vite, Tailwind CSS v4, Lucide
React and Axios.

The frontend calls backend APIs through the NEXORA API Gateway, not
directly through individual microservices.

  Component                 Development URL
  ------------------------- -------------------------
  React / Vite              `http://localhost:5173`
  API Gateway               `http://localhost:8080`
  Identity Service          `http://localhost:8081`
  Eureka Discovery Server   `http://localhost:8761`

Project location: `nexora/frontend/nexora-web/`.

## 2. React, TypeScript and Vite

The project was created using Vite's React + TypeScript template.

-   **React** builds the user interface from reusable components.
-   **TypeScript** adds static types and makes data contracts explicit.
-   **Vite** provides the development server, build tooling and
    environment-variable support.

## 3. Tailwind CSS

Installed with:

``` bash
npm install tailwindcss @tailwindcss/vite
```

`vite.config.ts`:

``` ts
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
})
```

`src/index.css`:

``` css
@import "tailwindcss";
@import "./styles/theme.css";

* {
  box-sizing: border-box;
}

html,
body,
#root {
  min-height: 100%;
  margin: 0;
}

body {
  min-width: 320px;
  background: var(--color-background);
  color: var(--color-text-primary);
}
```

Tailwind is a utility-first CSS framework. Classes such as `flex`,
`gap-4`, `rounded-lg` and `text-sm` apply common styles directly in JSX.

## 4. Theme system: dark and light modes

NEXORA uses a dark default theme, a light theme, and purple accent
colors.

`src/styles/theme.css`:

``` css
:root {
  font-family: Inter, system-ui, sans-serif;
  --color-primary: #8b5cf6;
  --color-primary-hover: #7c3aed;
  --color-primary-soft: #a78bfa;
  --color-success: #22c55e;
  --color-warning: #f59e0b;
  --color-danger: #ef4444;
}

:root,
[data-theme="dark"] {
  --color-background: #09090f;
  --color-surface: #11111b;
  --color-surface-elevated: #191927;
  --color-border: #29293b;
  --color-text-primary: #f4f4f8;
  --color-text-secondary: #a1a1b5;
  --color-text-muted: #717187;
}

[data-theme="light"] {
  --color-background: #f7f7fb;
  --color-surface: #ffffff;
  --color-surface-elevated: #f0eff6;
  --color-border: #e3e1eb;
  --color-text-primary: #171522;
  --color-text-secondary: #656276;
  --color-text-muted: #9290a0;
}

body {
  background: var(--color-background);
  color: var(--color-text-primary);
  transition: background-color 200ms ease, color 200ms ease;
}
```

CSS custom properties such as `--color-background` define reusable
values. `var(--color-background)` reads the value. Changing the
`data-theme` attribute switches the active set of theme values.

### ThemeContext

`src/contexts/ThemeContext.tsx`:

``` tsx
import {
  createContext,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react';

type Theme = 'light' | 'dark';

interface ThemeContextType {
  theme: Theme;
  toggleTheme: () => void;
  setTheme: (theme: Theme) => void;
}

const ThemeContext = createContext<ThemeContextType | undefined>(undefined);

interface ThemeProviderProps {
  children: ReactNode;
}

export function ThemeProvider({ children }: ThemeProviderProps) {
  const [theme, setTheme] = useState<Theme>(() => {
    const savedTheme = localStorage.getItem('nexora-theme');
    if (savedTheme === 'light' || savedTheme === 'dark') return savedTheme;
    return 'dark';
  });

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
    localStorage.setItem('nexora-theme', theme);
  }, [theme]);

  const toggleTheme = () => {
    setTheme((currentTheme) =>
      currentTheme === 'dark' ? 'light' : 'dark'
    );
  };

  return (
    <ThemeContext.Provider value={{ theme, toggleTheme, setTheme }}>
      {children}
    </ThemeContext.Provider>
  );
}

export function useTheme() {
  const context = useContext(ThemeContext);
  if (!context) throw new Error('useTheme must be used within ThemeProvider');
  return context;
}
```

`src/main.tsx` wraps the app in the provider:

``` tsx
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './App.tsx';
import { ThemeProvider } from './contexts/ThemeContext';
import './index.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ThemeProvider>
      <App />
    </ThemeProvider>
  </StrictMode>
);
```

Concepts:

-   `createContext` creates a shared context.
-   `useContext` reads the nearest provider's value.
-   `useState` stores the selected theme; changing it triggers a React
    render.
-   `useEffect` performs side effects after rendering. Here it updates
    the document theme and local storage when `theme` changes.
-   `localStorage` persists the theme across browser reloads.
-   `children` represents the content nested inside `ThemeProvider`.
-   Lazy initialization with `useState(() => ...)` reads the saved theme
    when the component initializes.

## 5. Reusable UI components

Current component structure:

``` text
src/components/ui/
├── Button.tsx
├── Input.tsx
└── Card.tsx
```

### Button

`Button.tsx` accepts a `variant`, `children`, `fullWidth`, standard HTML
button attributes and optional additional classes.

Important TypeScript concepts:

-   `ButtonProps` defines the component's props.
-   `extends ButtonHTMLAttributes<HTMLButtonElement>` reuses native
    button prop types.
-   `ReactNode` represents renderable child content.
-   `...props` forwards remaining properties to the native button.
-   `Record<ButtonVariant, string>` maps each allowed variant to its
    Tailwind classes.

### Input

`Input.tsx` supports a label, validation error, hint, password
visibility and standard HTML input props.

Important concepts:

-   `useId()` creates a stable unique ID for associating a label and
    input.
-   `useState()` stores whether the password is visible.
-   `aria-invalid` communicates invalid state to assistive technology.
-   `aria-describedby` associates the input with its error or hint.
-   `...props` forwards properties such as `value`, `onChange`, `name`
    and `placeholder`.

Lucide React supplies the `Eye` and `EyeOff` icons.

### Card

`Card.tsx` provides a consistent surface, border, shadow, rounded
corners and configurable padding (`sm`, `md`, `lg`). It accepts
`children`, `className` and standard `div` attributes.

Reusable components help avoid duplicating UI implementation across
pages.

## 6. Registration page and React form concepts

Page: `src/pages/auth/RegisterPage.tsx`.

The page contains first name, last name, work email, password and
confirm-password fields, a theme switcher, and a Create Account button.

### Form interfaces

``` tsx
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
```

`RegisterForm` describes the form data. `RegisterErrors` describes
optional validation messages. The `?` means a property may be absent.

### Initial values and state

``` tsx
const initialForm: RegisterForm = {
  firstName: '',
  lastName: '',
  email: '',
  password: '',
  confirmPassword: '',
};

const [formData, setFormData] = useState<RegisterForm>(initialForm);
const [errors, setErrors] = useState<RegisterErrors>({});
const [successMessage, setSuccessMessage] = useState('');
const [isSubmitting, setIsSubmitting] = useState(false);
const [apiError, setApiError] = useState('');
```

  State              Responsibility
  ------------------ ------------------------------------
  `formData`         Values entered into the form
  `errors`           Frontend validation errors
  `successMessage`   Registration success feedback
  `isSubmitting`     Whether the API request is running
  `apiError`         Backend or network error feedback

`useState` stores component state between renders. Calling its setter
schedules a render with the new value.

### Controlled inputs

Example:

``` tsx
<Input
  name="firstName"
  value={formData.firstName}
  onChange={handleChange}
  error={errors.firstName}
/>
```

A controlled input gets its displayed value from React state. Its change
handler updates that state. This keeps form data in one predictable
place.

### Events and event handlers

An event is an action such as typing or submitting. An event handler is
a function that responds to that action.

``` tsx
const handleChange = (
  event: React.ChangeEvent<HTMLInputElement>
) => {
  const { name, value } = event.target;

  setFormData((previous) => ({
    ...previous,
    [name]: value,
  }));

  setErrors((previous) => ({
    ...previous,
    [name]: undefined,
  }));

  setSuccessMessage('');
};
```

-   `event` is the input change event.
-   `event.target` is the input element.
-   `name` identifies the field; `value` contains its current value.
-   `...previous` copies the previous state object.
-   `[name]: value` updates the property whose key matches the input's
    `name`.

This lets one handler update all form fields.

### Form submission

``` tsx
const handleRegister = async (
  event: FormEvent<HTMLFormElement>
) => {
  event.preventDefault();
};
```

`preventDefault()` stops the browser's default form submission behavior,
such as a page reload. React handles the submission instead.

### Validation

The `validateForm()` function checks required names, basic email format,
password presence and minimum length, confirm-password presence, and
whether both passwords match.

It builds a `newErrors` object, saves it in state and returns:

``` tsx
return Object.keys(newErrors).length === 0;
```

`Object.keys()` returns the object's property names. An empty list means
no validation errors were found.

The form uses `noValidate` so native browser validation does not block
the custom validation flow.

Frontend validation is for user experience. Backend validation remains
authoritative and must independently validate every request.

## 7. Axios and centralized HTTP configuration

Axios is an HTTP client library used by the React application to call
backend APIs. It serves a role similar to Java's `RestClient` or
`WebClient` when making HTTP calls.

Installed with:

``` bash
npm install axios
```

### Environment variable

A `.env` file in the Vite project root contains:

``` env
VITE_API_BASE_URL=http://localhost:8080
```

Vite exposes variables prefixed with `VITE_` through `import.meta.env`.

The value is the API Gateway base URL. It is not a secret. Restart the
Vite development server after changing environment variables.

### apiClient.ts

File: `src/services/api/apiClient.ts`

``` ts
import axios from 'axios';

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 10000,
});

export default apiClient;
```

This file configures the shared HTTP client:

-   `axios.create()` creates a reusable Axios instance.
-   `baseURL` defines the common backend URL.
-   `headers` defines default request headers.
    `Content-Type: application/json` indicates a JSON request body.
-   `timeout: 10000` sets a 10-second request timeout.

Without a shared client:

``` ts
axios.post('http://localhost:8080/api/v1/auth/register', request);
```

With the shared client:

``` ts
apiClient.post('/api/v1/auth/register', request);
```

Axios combines the base URL with the relative endpoint.

**Remember:** `apiClient.ts` configures how we communicate with the
backend. It does not define what each business API does.

## 8. Authentication API service

File: `src/services/auth/authService.ts`

``` ts
import apiClient from '../api/apiClient';

export interface RegisterRequest {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  confirmPassword: string;
}

export interface RegisterResponse {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  accountStatus: string;
  createdAt: string;
}

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
  errors: {
    field: string;
    message: string;
  }[];
}

export const registerUser = async (
  request: RegisterRequest
): Promise<ApiResponse<RegisterResponse>> => {
  const response = await apiClient.post<ApiResponse<RegisterResponse>>(
    '/api/v1/auth/register',
    request
  );

  return response.data;
};
```

### Request and response interfaces

`RegisterRequest` describes the JSON sent to Spring Boot.
`RegisterResponse` describes the registration data returned by Spring
Boot.

These are conceptually similar to Java DTOs. TypeScript interfaces
provide compile-time type checking; they do not validate incoming JSON
at runtime or automatically transform it.

### Generic response wrapper

`ApiResponse<T>` is reusable for different response payloads. For
registration, `T` is `RegisterResponse`, so the complete type is
`ApiResponse<RegisterResponse>`.

### Promise, async and await

An HTTP request takes time. Axios returns a Promise representing a
result that will be available later.

-   `async` allows a function to use `await`.
-   `await` waits for the Promise to settle before continuing.
-   `Promise<ApiResponse<RegisterResponse>>` says the function returns a
    Promise that resolves to that response shape.
-   `response.data` is the response body returned by Axios.

## 9. Connecting the registration page to the API

The page imports:

``` tsx
import axios from 'axios';
import { registerUser } from '../../services/auth/authService';
```

The submit handler calls the service after frontend validation:

``` tsx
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
      setSuccessMessage(response.message);
      setFormData(initialForm);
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
```

Execution flow:

1.  User clicks Create Account.
2.  React invokes `handleRegister`.
3.  `preventDefault()` prevents a page reload.
4.  `validateForm()` checks the form.
5.  `setIsSubmitting(true)` updates the loading state.
6.  `registerUser()` calls the authentication service.
7.  The service uses `apiClient` to send the HTTP POST request.
8.  API Gateway routes the request to Identity Service.
9.  Identity Service validates the request, hashes the password and
    saves the user.
10. Axios receives the response.
11. React displays success or error feedback.
12. `finally` resets the loading state.

`try` contains the request and success handling. `catch` handles errors.
`finally` runs after either success or failure.

`axios.isAxiosError()` helps identify Axios errors so the UI can inspect
an HTTP response when one exists.

The submit button is disabled while submitting:

``` tsx
disabled={isSubmitting}
```

Its text changes based on the loading state:

``` tsx
{isSubmitting ? 'Creating Account...' : 'Create Account'}
```

This gives feedback and helps prevent repeated submissions while the
request is running.

## 10. CORS configuration in API Gateway

The frontend runs at `http://localhost:5173` and the API Gateway at
`http://localhost:8080`. Since the ports differ, they are different
origins.

CORS means Cross-Origin Resource Sharing. It is a browser-enforced
mechanism that lets a server specify which origins may access its
resources. Some requests cause the browser to send an `OPTIONS`
preflight request before the actual request.

NEXORA configures CORS at the API Gateway because the frontend calls the
Gateway rather than individual microservices.

Complete current Gateway `application.yml`:

``` yaml
server:
  port: 8080

spring:
  application:
    name: nexora-api-gateway

  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: identity-service
              uri: lb://NEXORA-IDENTITY-SERVICE
              predicates:
                - Path=/api/v1/auth/**

          globalcors:
            cors-configurations:
              '[/**]':
                allowedOrigins:
                  - "http://localhost:5173"
                allowedMethods:
                  - GET
                  - POST
                  - PUT
                  - PATCH
                  - DELETE
                  - OPTIONS
                allowedHeaders:
                  - "*"
                allowCredentials: false

eureka:
  client:
    register-with-eureka: true
    fetch-registry: true
    service-url:
      defaultZone: http://localhost:8761/eureka/

  instance:
    prefer-ip-address: true

management:
  endpoints:
    web:
      exposure:
        include: health,info
```

CORS settings:

  -----------------------------------------------------------------------
  Setting                             Purpose
  ----------------------------------- -----------------------------------
  `globalcors`                        Central Gateway CORS configuration

  `'[/**]'`                           Applies the rule to all Gateway
                                      paths

  `allowedOrigins`                    Allows the React development origin

  `allowedMethods`                    Allows the listed HTTP methods

  `allowedHeaders`                    Allows the listed request headers

  `allowCredentials`                  Controls cross-origin credentials
                                      such as cookies
  -----------------------------------------------------------------------

The current setup uses `allowCredentials: false` because this
registration flow does not use cross-origin cookies. Production should
allow only trusted frontend origins.

## 11. Separation of responsibilities and SRP

Current frontend structure:

``` text
src/
├── components/
│   └── ui/
│       ├── Button.tsx
│       ├── Input.tsx
│       └── Card.tsx
├── contexts/
│   └── ThemeContext.tsx
├── pages/
│   └── auth/
│       └── RegisterPage.tsx
├── services/
│   ├── api/
│   │   └── apiClient.ts
│   └── auth/
│       └── authService.ts
├── styles/
│   └── theme.css
├── App.tsx
├── index.css
└── main.tsx
```

The separation follows the Single Responsibility Principle:

  Module               Responsibility
  -------------------- ---------------------------------------------
  `apiClient.ts`       Shared HTTP client configuration
  `authService.ts`     Authentication API operations
  `RegisterPage.tsx`   Registration UI, form state and interaction
  `Input.tsx`          Reusable input UI
  `Button.tsx`         Reusable button UI
  `Card.tsx`           Reusable card UI
  `ThemeContext.tsx`   Shared theme state and behavior
  `theme.css`          Theme design tokens

The distinction to remember:

-   **apiClient:** How do we communicate with the backend?
-   **authService:** Which authentication operation do we want to
    perform?
-   **RegisterPage:** When should the UI call that operation, and how
    should it respond?

Later, other service modules such as `projectService.ts`,
`taskService.ts` and `employeeService.ts` can use the same `apiClient`.

A future shared request interceptor could attach an access token to
requests made through this client. The token-storage and authentication
design should be decided before implementing that.

## 12. Java-to-React comparisons

These are learning analogies, not exact equivalents:

  -----------------------------------------------------------------------
  React / TypeScript                  Related Java idea
  ----------------------------------- -----------------------------------
  TypeScript interface                DTO shape or interface contract

  `useState`                          State held by a component, with
                                      React-managed updates

  React component                     Reusable UI unit

  Props                               Values passed to a constructor or
                                      method

  Context                             Shared dependency/value available
                                      to a component tree

  Axios                               `RestClient` / `WebClient` for HTTP
                                      calls

  `async/await`                       Asynchronous result handling

  `try/catch/finally`                 Java exception handling

  API service module                  Client-side service module

  `useEffect`                         Side-effect mechanism related to
                                      component rendering, not a direct
                                      one-method equivalent
  -----------------------------------------------------------------------

## 13. Completed milestones

-   [x] Created React + TypeScript project using Vite.
-   [x] Installed and configured Tailwind CSS v4.
-   [x] Installed Lucide React.
-   [x] Created light and dark theme design tokens.
-   [x] Implemented ThemeContext and ThemeProvider.
-   [x] Implemented reusable Button, Input and Card components.
-   [x] Created responsive registration page.
-   [x] Implemented controlled form inputs and frontend validation.
-   [x] Installed Axios.
-   [x] Created Vite `.env` with API Gateway base URL.
-   [x] Created centralized `apiClient.ts`.
-   [x] Created `authService.ts`.
-   [x] Configured CORS in API Gateway.
-   [x] Connected registration page to the backend.
-   [x] Successfully registered a user from the React application.

## 14. Planned next topics

1.  Email verification page and registration verification flow.
2.  React Router and public/protected routes.
3.  Login page and login API integration.
4.  Authentication state management.
5.  JWT handling and secure token-storage design.
6.  Shared API error handling and Axios interceptors.
7.  Authenticated application layout and dashboard.
8.  Project, task, employee and other NEXORA modules.
9.  Automated frontend tests during the dedicated testing phase.

### Learning approach

Before each implementation step, first explain only the concepts and
React APIs needed for that feature, why they are needed, and how they
work. Then implement one small step, explain its execution flow, and
verify it before moving on.
