import { apiRequest } from './apiClient';
import {
  SubscriptionPlanResponse,
  OrganizationResponse,
  CreateOrganizationRequest,
  UpdateOrganizationStatusRequest,
  TenantAnalyticsResponse,
  ApplicationModuleCatalogDto,
} from '../types/api';

/**
 * Service for Platform Super Admin operations:
 * Tenant provisioning, subscription quotas, and platform analytics.
 */
export const platformService = {
  /**
   * Fetch all subscription plans supported by the platform.
   */
  async getAllPlans(): Promise<SubscriptionPlanResponse[]> {
    return apiRequest<SubscriptionPlanResponse[]>('/platform/plans');
  },

  /**
   * Fetch all registered organizations/schools across the platform.
   */
  async getAllOrganizations(): Promise<OrganizationResponse[]> {
    return apiRequest<OrganizationResponse[]>('/platform/organizations');
  },

  /**
   * Resolve an organization by its human-readable slug without revealing numeric IDs.
   */
  async getOrganizationBySlug(slug: string): Promise<OrganizationResponse> {
    return apiRequest<OrganizationResponse>(`/platform/organizations/slug/${slug}`);
  },

  /**
   * Onboard a new organization/school with an assigned subscription plan.
   */
  async createOrganization(request: CreateOrganizationRequest): Promise<OrganizationResponse> {
    return apiRequest<OrganizationResponse>('/platform/organizations', {
      method: 'POST',
      body: JSON.stringify(request),
    });
  },

  /**
   * Update the status of an organization (e.g. ACTIVE, SUSPENDED, INACTIVE).
   */
  async updateOrganizationStatus(
    id: number,
    request: UpdateOrganizationStatusRequest
  ): Promise<OrganizationResponse> {
    return apiRequest<OrganizationResponse>(`/platform/organizations/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify(request),
    });
  },

  /**
   * Resend the onboarding setup email and fresh OTP for a pending organization.
   */
  async resendOrganizationInvite(id: number): Promise<OrganizationResponse> {
    return apiRequest<OrganizationResponse>(`/platform/organizations/${id}/resend-invite`, {
      method: 'POST',
    });
  },

  /**
   * Retrieve real-time quota telemetry and aggregated metrics for a specific tenant.
   */
  async getTenantAnalytics(id: number): Promise<TenantAnalyticsResponse> {
    return apiRequest<TenantAnalyticsResponse>(`/platform/organizations/${id}/analytics`);
  },

  /**
   * Fetch master platform catalog of operable applications.
   */
  async getApplicationCatalog(): Promise<ApplicationModuleCatalogDto[]> {
    return apiRequest<ApplicationModuleCatalogDto[]>('/platform/applications/catalog');
  },

  /**
   * Update the set of enabled applications for a specific tenant organization.
   */
  async updateOrganizationApplications(
    id: number,
    enabledApplications: string[]
  ): Promise<OrganizationResponse> {
    return apiRequest<OrganizationResponse>(`/platform/organizations/${id}/applications`, {
      method: 'PUT',
      body: JSON.stringify({ enabledApplications }),
    });
  },

  /**
   * Fetch all registered and invited platform operators.
   */
  async getOperators(): Promise<import('../types/api').OperatorResponse[]> {
    return apiRequest<import('../types/api').OperatorResponse[]>('/platform/operators');
  },

  /**
   * Send an invitation to a new platform operator.
   */
  async inviteOperator(request: import('../types/api').InviteOperatorRequest): Promise<import('../types/api').OperatorResponse> {
    return apiRequest<import('../types/api').OperatorResponse>('/platform/operators/invite', {
      method: 'POST',
      body: JSON.stringify(request),
    });
  },

  /**
   * Revoke an active pending invitation.
   */
  async revokeInvitation(id: number): Promise<{ message: string }> {
    return apiRequest<{ message: string }>(`/platform/operators/invitations/${id}`, {
      method: 'DELETE',
    });
  },

  /**
   * Remove an operator user account.
   */
  async removeOperator(userId: number): Promise<{ message: string }> {
    return apiRequest<{ message: string }>(`/platform/operators/${userId}`, {
      method: 'DELETE',
    });
  },
};
