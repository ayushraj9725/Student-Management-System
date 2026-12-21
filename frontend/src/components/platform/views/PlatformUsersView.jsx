import React, { useState, useEffect, useCallback } from 'react';
import {
  Users,
  Plus,
  CheckCircle2,
  Clock,
  Trash2,
  XCircle,
  Copy,
  Check,
  Shield,
  RefreshCw,
  Mail,
  UserCheck
} from 'lucide-react';
import { platformService } from '../../../services/platformService';
import SmoothDropdown from '../../common/SmoothDropdown';
import { formatLabel } from '../../../utils/formatLabel';

const ROLE_OPTIONS = [
  { value: 'PLATFORM_SUPER_ADMIN', label: 'Super Admin' },
  { value: 'ONBOARDING_SPECIALIST', label: 'Onboarding Specialist' },
  { value: 'SUPPORT_ENGINEER', label: 'Support Engineer' },
  { value: 'BILLING_OPERATIONS', label: 'Billing Operations' }
];

const ROLE_LABELS = {
  PLATFORM_SUPER_ADMIN: 'Super Admin',
  ONBOARDING_SPECIALIST: 'Onboarding Specialist',
  SUPPORT_ENGINEER: 'Support Engineer',
  BILLING_OPERATIONS: 'Billing Operations',
  SUPER_ADMIN: 'Super Admin',
  ADMIN: 'Admin'
};

export default function PlatformUsersView({ showToast, currentUser }) {
  const [operators, setOperators] = useState([]);
  const [loading, setLoading] = useState(true);
  const [isInviteOpen, setIsInviteOpen] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [copiedLink, setCopiedLink] = useState(null);
  const [recentInviteLink, setRecentInviteLink] = useState(null);

  const [formData, setFormData] = useState({
    fullName: '',
    email: '',
    role: 'SUPPORT_ENGINEER',
    phoneNumber: ''
  });

  const userRole = (currentUser?.role || '').toUpperCase();
  const isSuperAdmin = Boolean(
    currentUser?.isSuperAdmin ||
    userRole === 'PLATFORM_SUPER_ADMIN' ||
    userRole === 'ROLE_PLATFORM_SUPER_ADMIN' ||
    currentUser?.username === 'superadmin'
  );

  const loadOperators = useCallback(async () => {
    setLoading(true);
    try {
      const data = await platformService.getOperators();
      setOperators(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error('Failed to load platform operators:', err);
      if (showToast) {
        showToast(err?.message || 'Failed to fetch platform operators', 'error');
      }
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  useEffect(() => {
    loadOperators();
  }, [loadOperators]);

  const handleSendInvite = async (e) => {
    e.preventDefault();
    if (!formData.fullName.trim() || !formData.email.trim()) {
      if (showToast) showToast('Please enter both name and email', 'error');
      return;
    }

    setIsSubmitting(true);
    try {
      const response = await platformService.inviteOperator({
        fullName: formData.fullName.trim(),
        email: formData.email.trim().toLowerCase(),
        role: formData.role,
        phoneNumber: formData.phoneNumber.trim() || undefined
      });

      if (showToast) {
        showToast(`Invitation successfully sent to ${response.email}`, 'success');
      }

      if (response.invitationToken && typeof window !== 'undefined') {
        setRecentInviteLink(`${window.location.origin}/setup-password?token=${response.invitationToken}`);
      }

      setFormData({
        fullName: '',
        email: '',
        role: 'SUPPORT_ENGINEER',
        phoneNumber: ''
      });
      setIsInviteOpen(false);
      loadOperators();
    } catch (err) {
      console.error('Error sending operator invitation:', err);
      if (showToast) {
        showToast(err?.message || 'Failed to send operator invitation', 'error');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleRevoke = async (id, email) => {
    if (!window.confirm(`Are you sure you want to revoke the invitation for ${email}?`)) {
      return;
    }
    try {
      await platformService.revokeInvitation(id);
      if (showToast) showToast(`Invitation for ${email} has been revoked`, 'success');
      loadOperators();
    } catch (err) {
      console.error('Failed to revoke invitation:', err);
      if (showToast) showToast(err?.message || 'Failed to revoke invitation', 'error');
    }
  };

  const handleRemoveOperator = async (userId, email) => {
    if (!window.confirm(`Are you sure you want to remove ${email} from platform operators?`)) {
      return;
    }
    try {
      await platformService.removeOperator(userId);
      if (showToast) showToast(`Operator ${email} removed successfully`, 'success');
      loadOperators();
    } catch (err) {
      console.error('Failed to remove operator:', err);
      if (showToast) showToast(err?.message || 'Failed to remove operator', 'error');
    }
  };

  const handleCopyLink = (link) => {
    navigator.clipboard.writeText(link);
    setCopiedLink(link);
    if (showToast) showToast('Activation link copied to clipboard', 'info');
    setTimeout(() => setCopiedLink(null), 3000);
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 24, paddingBottom: 32 }}>
      {/* Header matching Image 8 & Image 9 */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 16 }}>
        <div>
          <h1 style={{ fontSize: '1.4rem', fontWeight: 700, color: '#0f172a', margin: 0 }}>
            Platform Users
          </h1>
          <p style={{ fontSize: '0.875rem', color: '#64748b', margin: '4px 0 0 0' }}>
            Internal MySchool Care operators with access to the Platform Control Plane.
          </p>
        </div>

        {isSuperAdmin && (
          <button
            type="button"
            onClick={() => {
              setIsInviteOpen((prev) => !prev);
              setRecentInviteLink(null);
            }}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 8,
              backgroundColor: '#172b4d',
              color: '#ffffff',
              padding: '8px 16px',
              borderRadius: 6,
              fontWeight: 600,
              fontSize: '13px',
              border: '1px solid #172b4d',
              cursor: 'pointer',
              boxShadow: '0 1px 2px 0 rgba(0, 0, 0, 0.05)',
              transition: 'background-color 0.15s ease'
            }}
            onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#112038')}
            onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#172b4d')}
          >
            <Plus size={16} />
            <span>Invite Platform Operator</span>
          </button>
        )}
      </div>

      {/* Generated Activation Link Banner */}
      {recentInviteLink && (
        <div
          style={{
            backgroundColor: '#f0fdf4',
            border: '1px solid #bbf7d0',
            borderRadius: 8,
            padding: '14px 18px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 12
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 10, minWidth: 0 }}>
            <CheckCircle2 size={18} color="#16a34a" style={{ flexShrink: 0 }} />
            <div style={{ fontSize: '13px', color: '#166534', overflow: 'hidden', textOverflow: 'ellipsis' }}>
              <span style={{ fontWeight: 600 }}>Invitation Link Generated: </span>
              <span style={{ wordBreak: 'break-all', fontFamily: 'monospace' }}>{recentInviteLink}</span>
            </div>
          </div>
          <button
            type="button"
            onClick={() => handleCopyLink(recentInviteLink)}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              backgroundColor: '#ffffff',
              border: '1px solid #86efac',
              borderRadius: 6,
              padding: '6px 12px',
              fontSize: '12px',
              fontWeight: 600,
              color: '#15803d',
              cursor: 'pointer',
              flexShrink: 0
            }}
          >
            {copiedLink === recentInviteLink ? <Check size={14} /> : <Copy size={14} />}
            <span>{copiedLink === recentInviteLink ? 'Copied' : 'Copy Link'}</span>
          </button>
        </div>
      )}

      {/* Inline Invite Form matching Image 8 */}
      {isInviteOpen && (
        <div
          style={{
            backgroundColor: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: 8,
            padding: '20px 24px',
            boxShadow: '0 1px 3px 0 rgba(0, 0, 0, 0.05)'
          }}
        >
          <form onSubmit={handleSendInvite}>
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr)) auto',
                gap: 16,
                alignItems: 'flex-end'
              }}
            >
              {/* Full Name */}
              <div>
                <label style={{ display: 'block', fontSize: '12px', fontWeight: 600, color: '#334155', marginBottom: 6 }}>
                  Full Name
                </label>
                <input
                  type="text"
                  required
                  placeholder="Operator name"
                  value={formData.fullName}
                  onChange={(e) => setFormData({ ...formData, fullName: e.target.value })}
                  style={{
                    width: '100%',
                    padding: '8px 12px',
                    borderRadius: 6,
                    border: '1px solid #cbd5e1',
                    fontSize: '13px',
                    color: '#0f172a',
                    outline: 'none',
                    backgroundColor: '#ffffff',
                    boxSizing: 'border-box'
                  }}
                />
              </div>

              {/* Work Email */}
              <div>
                <label style={{ display: 'block', fontSize: '12px', fontWeight: 600, color: '#334155', marginBottom: 6 }}>
                  Work Email
                </label>
                <input
                  type="email"
                  required
                  placeholder="name@myschoolcare.in"
                  value={formData.email}
                  onChange={(e) => setFormData({ ...formData, email: e.target.value })}
                  style={{
                    width: '100%',
                    padding: '8px 12px',
                    borderRadius: 6,
                    border: '1px solid #cbd5e1',
                    fontSize: '13px',
                    color: '#0f172a',
                    outline: 'none',
                    backgroundColor: '#ffffff',
                    boxSizing: 'border-box'
                  }}
                />
              </div>

              {/* Platform Role - Smooth Dropdown */}
              <div>
                <label style={{ display: 'block', fontSize: '12px', fontWeight: 600, color: '#334155', marginBottom: 6 }}>
                  Platform Role
                </label>
                <SmoothDropdown
                  value={formData.role}
                  options={ROLE_OPTIONS}
                  onChange={(val) => setFormData({ ...formData, role: val })}
                  placeholder="Select Platform Role"
                  minWidth={220}
                  buttonStyle={{
                    padding: '8px 12px',
                    borderRadius: 6,
                    border: '1px solid #cbd5e1',
                    fontSize: '13px',
                    fontWeight: 500,
                    color: '#0f172a'
                  }}
                />
              </div>

              {/* Action Buttons */}
              <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                <button
                  type="submit"
                  disabled={isSubmitting}
                  style={{
                    backgroundColor: '#1d4ed8',
                    color: '#ffffff',
                    padding: '8px 18px',
                    borderRadius: 6,
                    fontWeight: 600,
                    fontSize: '13px',
                    border: 'none',
                    cursor: isSubmitting ? 'not-allowed' : 'pointer',
                    boxShadow: '0 1px 2px rgba(0, 0, 0, 0.05)',
                    whiteSpace: 'nowrap',
                    opacity: isSubmitting ? 0.7 : 1
                  }}
                >
                  {isSubmitting ? 'Sending...' : 'Send Invite'}
                </button>
                <button
                  type="button"
                  onClick={() => setIsInviteOpen(false)}
                  style={{
                    backgroundColor: 'transparent',
                    border: 'none',
                    color: '#64748b',
                    padding: '8px 12px',
                    borderRadius: 6,
                    fontWeight: 500,
                    fontSize: '13px',
                    cursor: 'pointer'
                  }}
                >
                  Cancel
                </button>
              </div>
            </div>
          </form>
        </div>
      )}

      {/* Directory Table matching Image 8 & Image 9 */}
      <div
        style={{
          backgroundColor: '#ffffff',
          borderRadius: 8,
          border: '1px solid #e2e8f0',
          overflow: 'hidden',
          boxShadow: '0 1px 3px 0 rgba(0, 0, 0, 0.03)'
        }}
      >
        <div style={{ overflowX: 'auto' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left', minWidth: 700 }}>
            <thead>
              <tr style={{ borderBottom: '1px solid #e2e8f0', backgroundColor: '#ffffff' }}>
                <th style={{ padding: '14px 20px', fontSize: '12px', fontWeight: 600, color: '#334155' }}>
                  Operator
                </th>
                <th style={{ padding: '14px 20px', fontSize: '12px', fontWeight: 600, color: '#334155' }}>
                  Role
                </th>
                <th style={{ padding: '14px 20px', fontSize: '12px', fontWeight: 600, color: '#334155' }}>
                  Status
                </th>
                <th style={{ padding: '14px 20px', fontSize: '12px', fontWeight: 600, color: '#334155' }}>
                  Last Active
                </th>
                <th style={{ padding: '14px 20px', fontSize: '12px', fontWeight: 600, color: '#334155', textAlign: 'right' }}>
                  Actions
                </th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={5} style={{ padding: '40px 20px', textAlign: 'center', color: '#94a3b8', fontSize: '13px' }}>
                    <RefreshCw size={20} className="animate-spin" style={{ margin: '0 auto 8px auto', display: 'block' }} />
                    Loading platform operators...
                  </td>
                </tr>
              ) : operators.length === 0 ? (
                <tr>
                  <td colSpan={5} style={{ padding: '40px 20px', textAlign: 'center', color: '#94a3b8', fontSize: '13px' }}>
                    No platform operators found. Click "+ Invite Platform Operator" to add team members.
                  </td>
                </tr>
              ) : (
                operators.map((op) => {
                  const isActive = op.status === 'ACTIVE';
                  const isInvited = op.status === 'INVITED';
                  const roleLabel = ROLE_LABELS[op.role] || op.role;

                  return (
                    <tr
                      key={`${op.isPendingInvite ? 'invite' : 'user'}-${op.id}`}
                      style={{
                        borderBottom: '1px solid #f1f5f9',
                        transition: 'background-color 0.15s ease'
                      }}
                      onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
                      onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#ffffff')}
                    >
                      {/* Operator Name & Email */}
                      <td style={{ padding: '14px 20px' }}>
                        <div style={{ display: 'flex', flexDirection: 'column' }}>
                          <span style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a' }}>
                            {op.fullName}
                          </span>
                          <span style={{ fontSize: '12px', color: '#64748b', marginTop: 2 }}>
                            {op.email}
                          </span>
                        </div>
                      </td>

                      {/* Role Label */}
                      <td style={{ padding: '14px 20px' }}>
                        <span style={{ fontSize: '13px', color: '#334155', fontWeight: 500 }}>
                          {roleLabel}
                        </span>
                      </td>

                      {/* Status Badge */}
                      <td style={{ padding: '14px 20px' }}>
                        {isActive ? (
                          <span
                            style={{
                              display: 'inline-flex',
                              alignItems: 'center',
                              gap: 5,
                              padding: '3px 9px',
                              borderRadius: 9999,
                              backgroundColor: '#ecfdf5',
                              border: '1px solid #a7f3d0',
                              color: '#059669',
                              fontSize: '11px',
                              fontWeight: 700,
                              letterSpacing: '0.04em'
                            }}
                          >
                            <CheckCircle2 size={12} strokeWidth={2.5} />
                            <span>ACTIVE</span>
                          </span>
                        ) : isInvited ? (
                          <span
                            style={{
                              display: 'inline-flex',
                              alignItems: 'center',
                              gap: 5,
                              padding: '3px 9px',
                              borderRadius: 9999,
                              backgroundColor: '#fffbeb',
                              border: '1px solid #fde68a',
                              color: '#d97706',
                              fontSize: '11px',
                              fontWeight: 700,
                              letterSpacing: '0.04em'
                            }}
                          >
                            <Clock size={12} strokeWidth={2.5} />
                            <span>INVITED</span>
                          </span>
                        ) : (
                          <span
                            style={{
                              display: 'inline-flex',
                              alignItems: 'center',
                              padding: '3px 9px',
                              borderRadius: 9999,
                              backgroundColor: '#f1f5f9',
                              border: '1px solid #cbd5e1',
                              color: '#64748b',
                              fontSize: '11px',
                              fontWeight: 700
                            }}
                          >
                            {formatLabel(op.status)}
                          </span>
                        )}
                      </td>

                      {/* Last Active */}
                      <td style={{ padding: '14px 20px' }}>
                        <span style={{ fontSize: '13px', color: '#64748b' }}>
                          {op.lastActive || (isInvited ? 'Pending invite' : 'Active')}
                        </span>
                      </td>

                      {/* Actions */}
                      <td style={{ padding: '14px 20px', textAlign: 'right' }}>
                        {!isSuperAdmin ? (
                          <span style={{ color: '#cbd5e1' }}>—</span>
                        ) : isInvited ? (
                          <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
                            {op.invitationToken && (
                              <button
                                type="button"
                                title="Copy Invitation Link"
                                onClick={() => handleCopyLink(`${window.location.origin}/setup-password?token=${op.invitationToken}`)}
                                style={{
                                  background: 'none',
                                  border: 'none',
                                  color: '#64748b',
                                  cursor: 'pointer',
                                  padding: 4
                                }}
                              >
                                <Copy size={15} />
                              </button>
                            )}
                            <button
                              type="button"
                              onClick={() => handleRevoke(op.id, op.email)}
                              style={{
                                background: 'none',
                                border: 'none',
                                color: '#dc2626',
                                fontSize: '12px',
                                fontWeight: 500,
                                cursor: 'pointer',
                                padding: '4px 8px',
                                borderRadius: 4
                              }}
                              onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#fef2f2')}
                              onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = 'transparent')}
                            >
                              Revoke
                            </button>
                          </div>
                        ) : (
                          op.role !== 'PLATFORM_SUPER_ADMIN' &&
                          op.email !== currentUser?.email && (
                            <button
                              type="button"
                              onClick={() => handleRemoveOperator(op.id, op.email)}
                              style={{
                                background: 'none',
                                border: 'none',
                                color: '#94a3b8',
                                cursor: 'pointer',
                                padding: 4,
                                borderRadius: 4
                              }}
                              title="Remove Operator"
                              onMouseEnter={(e) => {
                                e.currentTarget.style.color = '#dc2626';
                                e.currentTarget.style.backgroundColor = '#fef2f2';
                              }}
                              onMouseLeave={(e) => {
                                e.currentTarget.style.color = '#94a3b8';
                                e.currentTarget.style.backgroundColor = 'transparent';
                              }}
                            >
                              <Trash2 size={15} />
                            </button>
                          )
                        )}
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
