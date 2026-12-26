import apiClient from '../api/apiClient';

export interface RegisterRequest {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  confirmPassword: string;
}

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

export interface VerifyEmailRequest {
  sessionToken: string;
  otp: string;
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
): Promise<ApiResponse<RegistrationResult>> => {

  const response = await apiClient.post<ApiResponse<RegistrationResult>>(
    '/api/v1/auth/register',
    request
  );

  return response.data;
};

export const verifyEmail = async (
  request: VerifyEmailRequest
): Promise<ApiResponse<string>> => {

  const response = await apiClient.post<ApiResponse<string>>(
    '/api/v1/auth/verify-email',
    request
  );

  return response.data;
};