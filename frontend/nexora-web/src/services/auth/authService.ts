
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
