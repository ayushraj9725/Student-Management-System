'use client';

import React, { useState, useEffect, useMemo } from 'react';
import { rbacService } from '../../services/rbacService';
import SmoothDropdown from '../common/SmoothDropdown';
import { formatLabel } from '../../utils/formatLabel';
import {
  Users,
  Shield,
  Layers,
  UserPlus,
  Search,
  RefreshCw,
  CheckCircle2,
  Clock,
  Ban,
  Plus,
  X,
  ArrowRightLeft,
  Eye,
  Edit3,
  Lock
} from 'lucide-react';

export default function IamWorkspaceView({
  organization,
  activeTab = 'users',
  globalSearch = '',
  onShowToast
}) {
  const [members, setMembers] = useState([]);
  const [groups, setGroups] = useState([]);
  const [roles, setRoles] = useState([]);
  const [permissions, setPermissions] = useState([]);
  const [loading, setLoading] = useState(true);

  // Filters & Search
  const [userSearch, setUserSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [groupSearch, setGroupSearch] = useState('');
  const [roleSearch, setRoleSearch] = useState('');

  // Dual-search mapping states
  const [mapUserSearch, setMapUserSearch] = useState('');
  const [mapUserGroupSearch, setMapUserGroupSearch] = useState('');
  const [selectedMemberId, setSelectedMemberId] = useState(null);
  const [selectedGroupIdsForUser, setSelectedGroupIdsForUser] = useState([]);

  const [mapGroupSearch, setMapGroupSearch] = useState('');
  const [mapRoleSearch, setMapRoleSearch] = useState('');
  const [selectedGroupIdForRole, setSelectedGroupIdForRole] = useState(null);
  const [selectedRoleIdsForGroup, setSelectedRoleIdsForGroup] = useState([]);

  // Modals
  const [isAddStaffOpen, setIsAddStaffOpen] = useState(false);
  const [isAddGroupOpen, setIsAddGroupOpen] = useState(false);
  const [isAddRoleOpen, setIsAddRoleOpen] = useState(false);
  const [editingRoleId, setEditingRoleId] = useState(null);
  const [inspectedMember, setInspectedMember] = useState(null);

  // Forms
  const [staffForm, setStaffForm] = useState({
    fullName: '',
    email: '',
    username: '',
    provisionMode: 'INSTANT',
    password: '',
    roleIds: [],
    groupIds: []
  });
  const [groupForm, setGroupForm] = useState({ name: '', description: '' });
  const [roleForm, setRoleForm] = useState({ name: '', description: '', permissionIds: [] });
  const [submitting, setSubmitting] = useState(false);

  const loadAll = async () => {
    setLoading(true);
    try {
      const orgId = organization?.id;
      const [m, g, r, p] = await Promise.all([
        rbacService.getMembers(orgId),
        rbacService.getGroups(orgId),
        rbacService.getRoles(orgId),
        rbacService.getAllPermissions(orgId)
      ]);
      setMembers(Array.isArray(m) ? m : []);
      setGroups(Array.isArray(g) ? g : []);
      setRoles(Array.isArray(r) ? r : []);
      setPermissions(Array.isArray(p) ? p : []);
    } catch (err) {
      onShowToast?.(err.message || 'Failed to load IAM data.', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, [organization?.id]);

  // KPIs
  const totalStaff = members.length;
  const activeStaff = members.filter((m) => m.status === 'ACTIVE').length;
  const pendingStaff = members.filter((m) => m.status === 'PENDING_APPROVAL').length;
  const suspendedStaff = members.filter((m) => m.status === 'SUSPENDED').length;

  const effectiveUserQuery = (userSearch || globalSearch).trim().toLowerCase();

  const filteredMembers = useMemo(() => {
    return members.filter((m) => {
      if (statusFilter !== 'ALL' && m.status !== statusFilter) return false;
      if (!effectiveUserQuery) return true;
      return (
        (m.fullName || '').toLowerCase().includes(effectiveUserQuery) ||
        (m.email || '').toLowerCase().includes(effectiveUserQuery) ||
        (m.username || '').toLowerCase().includes(effectiveUserQuery)
      );
    });
  }, [members, statusFilter, effectiveUserQuery]);

  const filteredGroups = useMemo(() => {
    const q = (groupSearch || globalSearch).trim().toLowerCase();
    if (!q) return groups;
    return groups.filter(
      (g) => (g.name || '').toLowerCase().includes(q) || (g.description || '').toLowerCase().includes(q)
    );
  }, [groups, groupSearch, globalSearch]);

  const filteredRoles = useMemo(() => {
    const q = (roleSearch || globalSearch).trim().toLowerCase();
    if (!q) return roles;
    return roles.filter(
      (r) => (r.name || '').toLowerCase().includes(q) || (r.description || '').toLowerCase().includes(q)
    );
  }, [roles, roleSearch, globalSearch]);

  // Actions
  const handleProvisionStaff = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await rbacService.provisionStaffUser(staffForm, organization?.id);
      onShowToast?.('Staff member provisioned successfully.', 'success');
      setIsAddStaffOpen(false);
      setStaffForm({ fullName: '', email: '', username: '', provisionMode: 'INSTANT', password: '', roleIds: [], groupIds: [] });
      await loadAll();
    } catch (err) {
      onShowToast?.(err.message || 'Failed to provision staff.', 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleStatusChange = async (membershipId, newStatus) => {
    try {
      await rbacService.updateMembershipStatus(membershipId, newStatus, organization?.id);
      onShowToast?.(`Status updated to ${formatLabel(newStatus).toLowerCase()}.`, 'success');
      await loadAll();
    } catch (err) {
      onShowToast?.(err.message || 'Failed to update status.', 'error');
    }
  };

  const handleApprove = async (membershipId) => {
    try {
      await rbacService.approveStaffMembership(membershipId);
      onShowToast?.('Staff membership approved.', 'success');
      await loadAll();
    } catch (err) {
      onShowToast?.(err.message || 'Failed to approve member.', 'error');
    }
  };

  const handleCreateGroup = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await rbacService.createGroup(groupForm, organization?.id);
      onShowToast?.('Department/Group created.', 'success');
      setIsAddGroupOpen(false);
      setGroupForm({ name: '', description: '' });
      await loadAll();
    } catch (err) {
      onShowToast?.(err.message || 'Failed to create group.', 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleCreateRole = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      if (editingRoleId) {
        await rbacService.updateCustomRole(editingRoleId, roleForm, organization?.id);
        onShowToast?.('Custom role updated.', 'success');
      } else {
        await rbacService.createCustomRole(roleForm, organization?.id);
        onShowToast?.('Custom role created.', 'success');
      }
      setIsAddRoleOpen(false);
      setEditingRoleId(null);
      setRoleForm({ name: '', description: '', permissionIds: [] });
      await loadAll();
    } catch (err) {
      onShowToast?.(err.message || 'Failed to save role.', 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const openCreateRoleModal = () => {
    setEditingRoleId(null);
    setRoleForm({ name: '', description: '', permissionIds: [] });
    setIsAddRoleOpen(true);
  };

  const openEditRoleModal = (role) => {
    setEditingRoleId(role.id);
    setRoleForm({
      name: role.name || '',
      description: role.description || '',
      permissionIds: (role.permissions || []).map((p) => p.id)
    });
    setIsAddRoleOpen(true);
  };

  const handleMapUserToGroups = async () => {
    if (!selectedMemberId || selectedGroupIdsForUser.length === 0) {
      onShowToast?.('Select a staff member and at least one group.', 'error');
      return;
    }
    setSubmitting(true);
    try {
      await rbacService.assignGroupsToMember(selectedMemberId, selectedGroupIdsForUser);
      onShowToast?.('Groups assigned to staff member.', 'success');
      setSelectedGroupIdsForUser([]);
      await loadAll();
    } catch (err) {
      onShowToast?.(err.message || 'Failed to assign groups.', 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleMapRolesToGroup = async () => {
    if (!selectedGroupIdForRole || selectedRoleIdsForGroup.length === 0) {
      onShowToast?.('Select a group and at least one role.', 'error');
      return;
    }
    setSubmitting(true);
    try {
      await rbacService.assignRolesToGroup(selectedGroupIdForRole, selectedRoleIdsForGroup);
      onShowToast?.('Roles assigned to group.', 'success');
      setSelectedRoleIdsForGroup([]);
      await loadAll();
    } catch (err) {
      onShowToast?.(err.message || 'Failed to assign roles.', 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const cardStyle = {
    backgroundColor: '#ffffff',
    border: '1px solid #e2e8f0',
    borderRadius: '12px'
  };

  const inputStyle = {
    width: '100%',
    height: '38px',
    padding: '0 12px',
    borderRadius: '8px',
    border: '1px solid #e2e8f0',
    fontSize: '13px',
    color: '#0f172a',
    outline: 'none',
    boxSizing: 'border-box'
  };

  const primaryBtnStyle = {
    display: 'inline-flex',
    alignItems: 'center',
    gap: '7px',
    backgroundColor: '#172b4d',
    color: '#ffffff',
    border: '1px solid #172b4d',
    borderRadius: '6px',
    padding: '9px 16px',
    fontSize: '13px',
    fontWeight: 600,
    cursor: 'pointer'
  };

  const secondaryBtnStyle = {
    display: 'inline-flex',
    alignItems: 'center',
    gap: '6px',
    backgroundColor: '#ffffff',
    color: '#334155',
    border: '1px solid #cbd5e1',
    borderRadius: '6px',
    padding: '7px 12px',
    fontSize: '12px',
    fontWeight: 600,
    cursor: 'pointer'
  };

  const tabMeta = {
    users: { title: 'Users & Staff Directory', desc: 'Manage institutional staff accounts, provisioning, and access status.' },
    groups: { title: 'Departments & Groups', desc: 'Organize school staff into departments, committees, and functional teams.' },
    roles: { title: 'Roles & Capabilities', desc: 'Review system template roles and create custom school-scoped roles.' },
    'user-groups': { title: 'User-Group Mapping', desc: 'Search staff members and map them to one or more departments/groups.' },
    'role-groups': { title: 'Role-Group Mapping', desc: 'Search departments/groups and attach capability roles.' }
  }[activeTab] || { title: 'Identity & Access Management', desc: 'Tenant-scoped staff, groups, and role governance.' };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
      {/* Header Banner */}
      <section style={{ ...cardStyle, padding: '20px 24px', display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '14px' }}>
        <div>
          <div style={{ fontSize: '12px', color: '#64748b', fontWeight: 500, marginBottom: '4px' }}>
            {organization?.name || 'School'} · Identity & Access Management
          </div>
          <h1 style={{ fontSize: '1.35rem', fontWeight: 700, color: '#0f172a', margin: '0 0 4px 0' }}>
            {tabMeta.title}
          </h1>
          <p style={{ fontSize: '13px', color: '#64748b', margin: 0 }}>{tabMeta.desc}</p>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap' }}>
          <button type="button" onClick={loadAll} style={secondaryBtnStyle}>
            <RefreshCw size={14} />
            <span>Refresh</span>
          </button>
          {activeTab === 'users' && (
            <button type="button" onClick={() => setIsAddStaffOpen(true)} style={primaryBtnStyle}>
              <UserPlus size={15} />
              <span>Add Staff Member</span>
            </button>
          )}
          {activeTab === 'groups' && (
            <button type="button" onClick={() => setIsAddGroupOpen(true)} style={primaryBtnStyle}>
              <Plus size={15} />
              <span>Create Group</span>
            </button>
          )}
          {activeTab === 'roles' && (
            <button type="button" onClick={openCreateRoleModal} style={primaryBtnStyle}>
              <Plus size={15} />
              <span>Create Custom Role</span>
            </button>
          )}
        </div>
      </section>

      {/* 4-Column KPI Strip */}
      <section style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '16px' }}>
        {[
          { label: 'Total Staff', value: totalStaff, sub: `${activeStaff} active · ${suspendedStaff} suspended` },
          { label: 'Pending Approvals', value: pendingStaff, sub: 'Awaiting admin review' },
          { label: 'Departments & Groups', value: groups.length, sub: 'Organizational units' },
          { label: 'Available Roles', value: roles.length, sub: `${permissions.length} system capabilities` }
        ].map((kpi) => (
          <div key={kpi.label} style={{ ...cardStyle, padding: '18px 20px' }}>
            <div style={{ fontSize: '12px', color: '#64748b', fontWeight: 500, marginBottom: '6px' }}>{kpi.label}</div>
            <div style={{ fontSize: '1.5rem', fontWeight: 700, color: '#0f172a', marginBottom: '4px' }}>{kpi.value}</div>
            <div style={{ fontSize: '12px', color: '#94a3b8' }}>{kpi.sub}</div>
          </div>
        ))}
      </section>

      {/* TAB 1: USERS & STAFF */}
      {activeTab === 'users' && (
        <section style={{ ...cardStyle, overflow: 'hidden' }}>
          <div style={{ padding: '16px 20px', borderBottom: '1px solid #e2e8f0', display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '12px' }}>
            <div style={{ position: 'relative', width: '320px', maxWidth: '100%' }}>
              <Search size={14} color="#94a3b8" style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)' }} />
              <input
                type="text"
                value={userSearch}
                onChange={(e) => setUserSearch(e.target.value)}
                placeholder="Search staff by name, email, username..."
                style={{ ...inputStyle, paddingLeft: 34 }}
              />
            </div>

            <div style={{ display: 'flex', alignItems: 'center', gap: '6px', flexWrap: 'wrap' }}>
              {['ALL', 'ACTIVE', 'PENDING_APPROVAL', 'SUSPENDED'].map((st) => {
                const active = statusFilter === st;
                return (
                  <button
                    key={st}
                    type="button"
                    onClick={() => setStatusFilter(st)}
                    style={{
                      padding: '6px 12px',
                      borderRadius: '8px',
                      fontSize: '12px',
                      fontWeight: 500,
                      border: active ? '1px solid #0f172a' : '1px solid #e2e8f0',
                      backgroundColor: active ? '#0f172a' : '#ffffff',
                      color: active ? '#ffffff' : '#475569',
                      cursor: 'pointer'
                    }}
                  >
                    {st === 'ALL' ? 'All' : st === 'PENDING_APPROVAL' ? 'Pending' : st.charAt(0) + st.slice(1).toLowerCase()}
                  </button>
                );
              })}
            </div>
          </div>

          <div style={{ overflowX: 'auto' }}>
            <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left', fontSize: '13px' }}>
              <thead>
                <tr style={{ backgroundColor: '#f8fafc', borderBottom: '1px solid #e2e8f0', color: '#64748b', fontSize: '12px' }}>
                  <th style={{ padding: '12px 20px', fontWeight: 600 }}>Staff Identity</th>
                  <th style={{ padding: '12px 16px', fontWeight: 600 }}>Status</th>
                  <th style={{ padding: '12px 16px', fontWeight: 600 }}>Departments</th>
                  <th style={{ padding: '12px 16px', fontWeight: 600 }}>Roles</th>
                  <th style={{ padding: '12px 20px', fontWeight: 600, textAlign: 'right' }}>Actions</th>
                </tr>
              </thead>
              <tbody>
                {loading ? (
                  <tr><td colSpan={5} style={{ padding: 28, textAlign: 'center', color: '#64748b' }}>Loading staff directory...</td></tr>
                ) : filteredMembers.length === 0 ? (
                  <tr><td colSpan={5} style={{ padding: 28, textAlign: 'center', color: '#64748b' }}>No staff members match your filter.</td></tr>
                ) : (
                  filteredMembers.map((m) => (
                    <tr key={m.membershipId} style={{ borderBottom: '1px solid #f1f5f9' }}>
                      <td style={{ padding: '14px 20px' }}>
                        <div style={{ fontWeight: 600, color: '#0f172a' }}>{m.fullName}</div>
                        <div style={{ fontSize: '12px', color: '#64748b' }}>{m.username} · {m.email}</div>
                      </td>
                      <td style={{ padding: '14px 16px' }}>
                        <span
                          style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 5,
                            padding: '3px 10px',
                            borderRadius: '9999px',
                            fontSize: '11px',
                            fontWeight: 600,
                            backgroundColor: m.status === 'ACTIVE' ? '#f0fdf4' : m.status === 'SUSPENDED' ? '#fef2f2' : '#eff6ff',
                            color: m.status === 'ACTIVE' ? '#16a34a' : m.status === 'SUSPENDED' ? '#dc2626' : '#2563eb'
                          }}
                        >
                          {m.status === 'ACTIVE' ? <CheckCircle2 size={12} /> : m.status === 'SUSPENDED' ? <Ban size={12} /> : <Clock size={12} />}
                          <span>{formatLabel(m.status)}</span>
                        </span>
                      </td>
                      <td style={{ padding: '14px 16px', color: '#475569' }}>
                        {m.groupNames?.length ? m.groupNames.join(', ') : <span style={{ color: '#94a3b8' }}>Unassigned</span>}
                      </td>
                      <td style={{ padding: '14px 16px' }}>
                        <div style={{ display: 'flex', gap: 4, flexWrap: 'wrap' }}>
                          {(m.directRoles || []).concat(m.groupInheritedRoles || []).length === 0 ? (
                            <span style={{ color: '#94a3b8' }}>No roles</span>
                          ) : (
                            Array.from(new Set([...(m.directRoles || []), ...(m.groupInheritedRoles || [])])).map((r) => (
                              <span key={r} style={{ backgroundColor: '#eef2ff', color: '#4f46e5', padding: '2px 8px', borderRadius: 6, fontSize: '11px', fontWeight: 600 }}>
                                {r}
                              </span>
                            ))
                          )}
                        </div>
                      </td>
                      <td style={{ padding: '14px 20px', textAlign: 'right' }}>
                        <div style={{ display: 'inline-flex', gap: 6 }}>
                          <button type="button" onClick={() => setInspectedMember(m)} style={secondaryBtnStyle}>
                            <Eye size={13} />
                            <span>Inspect</span>
                          </button>
                          {m.status === 'PENDING_APPROVAL' && (
                            <button type="button" onClick={() => handleApprove(m.membershipId)} style={{ ...secondaryBtnStyle, color: '#16a34a', borderColor: '#bbf7d0' }}>
                              Approve
                            </button>
                          )}
                          {m.status === 'ACTIVE' ? (
                            <button type="button" onClick={() => handleStatusChange(m.membershipId, 'SUSPENDED')} style={{ ...secondaryBtnStyle, color: '#dc2626', borderColor: '#fecaca' }}>
                              Suspend
                            </button>
                          ) : m.status === 'SUSPENDED' ? (
                            <button type="button" onClick={() => handleStatusChange(m.membershipId, 'ACTIVE')} style={{ ...secondaryBtnStyle, color: '#16a34a', borderColor: '#bbf7d0' }}>
                              Activate
                            </button>
                          ) : null}
                        </div>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {/* TAB 2: DEPARTMENTS & GROUPS */}
      {activeTab === 'groups' && (
        <section style={{ ...cardStyle, overflow: 'hidden' }}>
          <div style={{ padding: '16px 20px', borderBottom: '1px solid #e2e8f0' }}>
            <div style={{ position: 'relative', width: '320px', maxWidth: '100%' }}>
              <Search size={14} color="#94a3b8" style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)' }} />
              <input
                type="text"
                value={groupSearch}
                onChange={(e) => setGroupSearch(e.target.value)}
                placeholder="Search departments or groups..."
                style={{ ...inputStyle, paddingLeft: 34 }}
              />
            </div>
          </div>

          <div style={{ overflowX: 'auto' }}>
            <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left', fontSize: '13px' }}>
              <thead>
                <tr style={{ backgroundColor: '#f8fafc', borderBottom: '1px solid #e2e8f0', color: '#64748b', fontSize: '12px' }}>
                  <th style={{ padding: '12px 20px', fontWeight: 600 }}>Department / Group Name</th>
                  <th style={{ padding: '12px 16px', fontWeight: 600 }}>Description</th>
                  <th style={{ padding: '12px 20px', fontWeight: 600, textAlign: 'right' }}>Group ID</th>
                </tr>
              </thead>
              <tbody>
                {filteredGroups.length === 0 ? (
                  <tr><td colSpan={3} style={{ padding: 28, textAlign: 'center', color: '#64748b' }}>No groups found. Create one to organize staff.</td></tr>
                ) : (
                  filteredGroups.map((g) => (
                    <tr key={g.id} style={{ borderBottom: '1px solid #f1f5f9' }}>
                      <td style={{ padding: '14px 20px', fontWeight: 600, color: '#0f172a' }}>{g.name}</td>
                      <td style={{ padding: '14px 16px', color: '#64748b' }}>{g.description || '—'}</td>
                      <td style={{ padding: '14px 20px', textAlign: 'right', color: '#94a3b8', fontFamily: 'monospace' }}>#{g.id}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {/* TAB 3: ROLES & CAPABILITIES */}
      {activeTab === 'roles' && (
        <section style={{ ...cardStyle, overflow: 'hidden' }}>
          <div style={{ padding: '16px 20px', borderBottom: '1px solid #e2e8f0' }}>
            <div style={{ position: 'relative', width: '320px', maxWidth: '100%' }}>
              <Search size={14} color="#94a3b8" style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)' }} />
              <input
                type="text"
                value={roleSearch}
                onChange={(e) => setRoleSearch(e.target.value)}
                placeholder="Search roles..."
                style={{ ...inputStyle, paddingLeft: 34 }}
              />
            </div>
          </div>

          <div style={{ overflowX: 'auto' }}>
            <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left', fontSize: '13px' }}>
              <thead>
                <tr style={{ backgroundColor: '#f8fafc', borderBottom: '1px solid #e2e8f0', color: '#64748b', fontSize: '12px' }}>
                  <th style={{ padding: '12px 20px', fontWeight: 600 }}>Role</th>
                  <th style={{ padding: '12px 16px', fontWeight: 600, whiteSpace: 'nowrap' }}>Scope</th>
                  <th style={{ padding: '12px 16px', fontWeight: 600 }}>Capabilities</th>
                  <th style={{ padding: '12px 20px', fontWeight: 600, textAlign: 'right', whiteSpace: 'nowrap' }}>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredRoles.map((r) => {
                  const isTemplate = Boolean(r.isSystemTemplate ?? r.systemTemplate ?? (r.organizationId == null));
                  return (
                    <tr key={r.id} style={{ borderBottom: '1px solid #f1f5f9' }}>
                      <td style={{ padding: '14px 20px' }}>
                        <div style={{ fontWeight: 600, color: '#0f172a' }}>{r.name}</div>
                        <div style={{ fontSize: '12px', color: '#64748b' }}>{r.description || '—'}</div>
                      </td>
                      <td style={{ padding: '14px 16px', whiteSpace: 'nowrap' }}>
                        <span style={{ display: 'inline-block', whiteSpace: 'nowrap', padding: '3px 10px', borderRadius: '9999px', fontSize: '11px', fontWeight: 600, backgroundColor: isTemplate ? '#f1f5f9' : '#eef2ff', color: isTemplate ? '#475569' : '#4f46e5' }}>
                          {isTemplate ? 'System Template' : 'Custom Role'}
                        </span>
                      </td>
                      <td style={{ padding: '14px 16px' }}>
                        <div style={{ display: 'flex', gap: 4, flexWrap: 'wrap' }}>
                          {(r.permissions || []).map((p) => (
                            <span key={p.id} style={{ backgroundColor: '#f8fafc', border: '1px solid #e2e8f0', color: '#334155', padding: '2px 7px', borderRadius: 6, fontSize: '11px' }}>
                              {p.code}
                            </span>
                          ))}
                        </div>
                      </td>
                      <td style={{ padding: '14px 20px', textAlign: 'right', whiteSpace: 'nowrap' }}>
                        {isTemplate ? (
                          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4, fontSize: '11px', color: '#94a3b8', fontWeight: 500 }}>
                            <Lock size={12} />
                            <span>Protected</span>
                          </span>
                        ) : (
                          <button type="button" onClick={() => openEditRoleModal(r)} style={secondaryBtnStyle}>
                            <Edit3 size={13} />
                            <span>Edit</span>
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {/* TAB 4: USER-GROUP MAPPING (Dual Search & Map) */}
      {activeTab === 'user-groups' && (
        <section style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '16px' }}>
          <div style={{ ...cardStyle, padding: '20px', display: 'flex', flexDirection: 'column', gap: '12px' }}>
            <h3 style={{ fontSize: '14px', fontWeight: 700, color: '#0f172a', margin: 0 }}>1. Search & Select Staff Member</h3>
            <input
              type="text"
              value={mapUserSearch}
              onChange={(e) => setMapUserSearch(e.target.value)}
              placeholder="Search staff by name or email..."
              style={inputStyle}
            />
            <div style={{ maxHeight: '300px', overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: '6px' }}>
              {members
                .filter((m) => !mapUserSearch || (m.fullName + m.email).toLowerCase().includes(mapUserSearch.toLowerCase()))
                .map((m) => {
                  const selected = selectedMemberId === m.membershipId;
                  return (
                    <button
                      key={m.membershipId}
                      type="button"
                      onClick={() => setSelectedMemberId(m.membershipId)}
                      style={{
                        textAlign: 'left',
                        padding: '10px 12px',
                        borderRadius: '8px',
                        border: selected ? '1px solid #4f46e5' : '1px solid #e2e8f0',
                        backgroundColor: selected ? '#eef2ff' : '#ffffff',
                        cursor: 'pointer'
                      }}
                    >
                      <div style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a' }}>{m.fullName}</div>
                      <div style={{ fontSize: '12px', color: '#64748b' }}>{m.email}</div>
                    </button>
                  );
                })}
            </div>
          </div>

          <div style={{ ...cardStyle, padding: '20px', display: 'flex', flexDirection: 'column', gap: '12px' }}>
            <h3 style={{ fontSize: '14px', fontWeight: 700, color: '#0f172a', margin: 0 }}>2. Search & Select Groups</h3>
            <input
              type="text"
              value={mapUserGroupSearch}
              onChange={(e) => setMapUserGroupSearch(e.target.value)}
              placeholder="Search departments/groups..."
              style={inputStyle}
            />
            <div style={{ maxHeight: '260px', overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: '6px' }}>
              {groups
                .filter((g) => !mapUserGroupSearch || g.name.toLowerCase().includes(mapUserGroupSearch.toLowerCase()))
                .map((g) => {
                  const checked = selectedGroupIdsForUser.includes(g.id);
                  return (
                    <label
                      key={g.id}
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        gap: '10px',
                        padding: '10px 12px',
                        borderRadius: '8px',
                        border: checked ? '1px solid #4f46e5' : '1px solid #e2e8f0',
                        backgroundColor: checked ? '#eef2ff' : '#ffffff',
                        cursor: 'pointer',
                        fontSize: '13px'
                      }}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() =>
                          setSelectedGroupIdsForUser((prev) =>
                            prev.includes(g.id) ? prev.filter((id) => id !== g.id) : [...prev, g.id]
                          )
                        }
                      />
                      <span style={{ fontWeight: 600, color: '#0f172a' }}>{g.name}</span>
                    </label>
                  );
                })}
            </div>
            <button type="button" disabled={submitting} onClick={handleMapUserToGroups} style={{ ...primaryBtnStyle, justifyContent: 'center' }}>
              <ArrowRightLeft size={15} />
              <span>{submitting ? 'Mapping...' : 'Assign Groups to User'}</span>
            </button>
          </div>
        </section>
      )}

      {/* TAB 5: ROLE-GROUP MAPPING (Dual Search & Map) */}
      {activeTab === 'role-groups' && (
        <section style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '16px' }}>
          <div style={{ ...cardStyle, padding: '20px', display: 'flex', flexDirection: 'column', gap: '12px' }}>
            <h3 style={{ fontSize: '14px', fontWeight: 700, color: '#0f172a', margin: 0 }}>1. Search & Select Department / Group</h3>
            <input
              type="text"
              value={mapGroupSearch}
              onChange={(e) => setMapGroupSearch(e.target.value)}
              placeholder="Search groups..."
              style={inputStyle}
            />
            <div style={{ maxHeight: '300px', overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: '6px' }}>
              {groups
                .filter((g) => !mapGroupSearch || g.name.toLowerCase().includes(mapGroupSearch.toLowerCase()))
                .map((g) => {
                  const selected = selectedGroupIdForRole === g.id;
                  return (
                    <button
                      key={g.id}
                      type="button"
                      onClick={() => setSelectedGroupIdForRole(g.id)}
                      style={{
                        textAlign: 'left',
                        padding: '10px 12px',
                        borderRadius: '8px',
                        border: selected ? '1px solid #4f46e5' : '1px solid #e2e8f0',
                        backgroundColor: selected ? '#eef2ff' : '#ffffff',
                        cursor: 'pointer'
                      }}
                    >
                      <div style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a' }}>{g.name}</div>
                      <div style={{ fontSize: '12px', color: '#64748b' }}>{g.description || 'Departmental group'}</div>
                    </button>
                  );
                })}
            </div>
          </div>

          <div style={{ ...cardStyle, padding: '20px', display: 'flex', flexDirection: 'column', gap: '12px' }}>
            <h3 style={{ fontSize: '14px', fontWeight: 700, color: '#0f172a', margin: 0 }}>2. Search & Select Roles</h3>
            <input
              type="text"
              value={mapRoleSearch}
              onChange={(e) => setMapRoleSearch(e.target.value)}
              placeholder="Search roles..."
              style={inputStyle}
            />
            <div style={{ maxHeight: '260px', overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: '6px' }}>
              {roles
                .filter((r) => !mapRoleSearch || r.name.toLowerCase().includes(mapRoleSearch.toLowerCase()))
                .map((r) => {
                  const checked = selectedRoleIdsForGroup.includes(r.id);
                  return (
                    <label
                      key={r.id}
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        gap: '10px',
                        padding: '10px 12px',
                        borderRadius: '8px',
                        border: checked ? '1px solid #4f46e5' : '1px solid #e2e8f0',
                        backgroundColor: checked ? '#eef2ff' : '#ffffff',
                        cursor: 'pointer',
                        fontSize: '13px'
                      }}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() =>
                          setSelectedRoleIdsForGroup((prev) =>
                            prev.includes(r.id) ? prev.filter((id) => id !== r.id) : [...prev, r.id]
                          )
                        }
                      />
                      <span style={{ fontWeight: 600, color: '#0f172a' }}>{r.name}</span>
                    </label>
                  );
                })}
            </div>
            <button type="button" disabled={submitting} onClick={handleMapRolesToGroup} style={{ ...primaryBtnStyle, justifyContent: 'center' }}>
              <ArrowRightLeft size={15} />
              <span>{submitting ? 'Mapping...' : 'Assign Roles to Group'}</span>
            </button>
          </div>
        </section>
      )}

      {/* MODAL: Add Staff */}
      {isAddStaffOpen && (
        <div style={{ position: 'fixed', inset: 0, backgroundColor: 'rgba(15,23,42,0.45)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 100, padding: 16 }}>
          <form onSubmit={handleProvisionStaff} style={{ ...cardStyle, width: '100%', maxWidth: 460, padding: 24, display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <h3 style={{ margin: 0, fontSize: '16px', fontWeight: 700, color: '#0f172a' }}>Add Staff Member</h3>
              <button type="button" onClick={() => setIsAddStaffOpen(false)} style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#64748b' }}><X size={18} /></button>
            </div>
            <input required placeholder="Full Name" value={staffForm.fullName} onChange={(e) => setStaffForm({ ...staffForm, fullName: e.target.value })} style={inputStyle} />
            <input required type="email" placeholder="Work Email" value={staffForm.email} onChange={(e) => setStaffForm({ ...staffForm, email: e.target.value })} style={inputStyle} />
            <SmoothDropdown
              fullWidth
              minWidth={0}
              ariaLabel="Provisioning mode"
              value={staffForm.provisionMode}
              onChange={(v) => setStaffForm({ ...staffForm, provisionMode: v })}
              options={[
                { value: 'INSTANT', label: 'Instant Password' },
                { value: 'EMAIL_INVITE', label: 'Email Invite (OTP)' }
              ]}
              buttonStyle={{ padding: '10px 12px', fontSize: 13, borderRadius: 8 }}
            />
            {staffForm.provisionMode === 'INSTANT' && (
              <input required minLength={6} type="password" placeholder="Temporary Password (min 6 chars)" value={staffForm.password} onChange={(e) => setStaffForm({ ...staffForm, password: e.target.value })} style={inputStyle} />
            )}
            <button type="submit" disabled={submitting} style={{ ...primaryBtnStyle, justifyContent: 'center' }}>
              {submitting ? 'Provisioning...' : 'Create Staff Account'}
            </button>
          </form>
        </div>
      )}

      {/* MODAL: Create Group */}
      {isAddGroupOpen && (
        <div style={{ position: 'fixed', inset: 0, backgroundColor: 'rgba(15,23,42,0.45)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 100, padding: 16 }}>
          <form onSubmit={handleCreateGroup} style={{ ...cardStyle, width: '100%', maxWidth: 420, padding: 24, display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <h3 style={{ margin: 0, fontSize: '16px', fontWeight: 700, color: '#0f172a' }}>Create Department / Group</h3>
              <button type="button" onClick={() => setIsAddGroupOpen(false)} style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#64748b' }}><X size={18} /></button>
            </div>
            <input required placeholder="Group Name (e.g. Science Faculty)" value={groupForm.name} onChange={(e) => setGroupForm({ ...groupForm, name: e.target.value })} style={inputStyle} />
            <input placeholder="Description" value={groupForm.description} onChange={(e) => setGroupForm({ ...groupForm, description: e.target.value })} style={inputStyle} />
            <button type="submit" disabled={submitting} style={{ ...primaryBtnStyle, justifyContent: 'center' }}>
              {submitting ? 'Creating...' : 'Create Group'}
            </button>
          </form>
        </div>
      )}

      {/* MODAL: Create / Edit Custom Role */}
      {isAddRoleOpen && (
        <div style={{ position: 'fixed', inset: 0, backgroundColor: 'rgba(15,23,42,0.45)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 100, padding: 16 }}>
          <form onSubmit={handleCreateRole} style={{ ...cardStyle, width: '100%', maxWidth: 460, padding: 24, display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <h3 style={{ margin: 0, fontSize: '16px', fontWeight: 700, color: '#0f172a' }}>
                {editingRoleId ? 'Edit Custom Role' : 'Create Custom Role'}
              </h3>
              <button type="button" onClick={() => { setIsAddRoleOpen(false); setEditingRoleId(null); }} style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#64748b' }}><X size={18} /></button>
            </div>
            <input required placeholder="Role Name (e.g. EXAM_COORDINATOR)" value={roleForm.name} onChange={(e) => setRoleForm({ ...roleForm, name: e.target.value })} style={inputStyle} />
            <input placeholder="Description" value={roleForm.description} onChange={(e) => setRoleForm({ ...roleForm, description: e.target.value })} style={inputStyle} />
            <div style={{ maxHeight: 260, overflowY: 'auto', border: '1px solid #e2e8f0', borderRadius: 8, padding: 12, display: 'flex', flexDirection: 'column', gap: 12 }}>
              {Object.entries(
                permissions.reduce((groups, p) => {
                  const groupTitle = p.applicationTitle || p.applicationCode || 'General Capabilities';
                  if (!groups[groupTitle]) groups[groupTitle] = [];
                  groups[groupTitle].push(p);
                  return groups;
                }, {})
              ).map(([appTitle, appPerms]) => {
                const allSelected = appPerms.every((p) => roleForm.permissionIds.includes(p.id));
                return (
                  <div key={appTitle} style={{ borderBottom: '1px solid #f1f5f9', paddingBottom: 8 }}>
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 6 }}>
                      <span style={{ fontSize: '12px', fontWeight: 700, color: '#0f172a' }}>{appTitle}</span>
                      <button
                        type="button"
                        onClick={() => {
                          const appIds = appPerms.map((p) => p.id);
                          setRoleForm((prev) => ({
                            ...prev,
                            permissionIds: allSelected
                              ? prev.permissionIds.filter((id) => !appIds.includes(id))
                              : Array.from(new Set([...prev.permissionIds, ...appIds]))
                          }));
                        }}
                        style={{ fontSize: '11px', fontWeight: 600, color: '#172b4d', background: 'none', border: 'none', cursor: 'pointer', padding: 0 }}
                      >
                        {allSelected ? 'Clear all' : 'Select all'}
                      </button>
                    </div>
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 5, paddingLeft: 4 }}>
                      {appPerms.map((p) => (
                        <label key={p.id} style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: '12px', color: '#334155', cursor: 'pointer' }}>
                          <input
                            type="checkbox"
                            checked={roleForm.permissionIds.includes(p.id)}
                            onChange={() =>
                              setRoleForm((prev) => ({
                                ...prev,
                                permissionIds: prev.permissionIds.includes(p.id)
                                  ? prev.permissionIds.filter((id) => id !== p.id)
                                  : [...prev.permissionIds, p.id]
                              }))
                            }
                          />
                          <span><strong>{p.code}</strong> — {p.description}</span>
                        </label>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>
            <button type="submit" disabled={submitting} style={{ ...primaryBtnStyle, justifyContent: 'center' }}>
              {submitting ? 'Saving...' : editingRoleId ? 'Save Changes' : 'Create Role'}
            </button>
          </form>
        </div>
      )}

      {/* MODAL: Inspect Member Capabilities */}
      {inspectedMember && (
        <div style={{ position: 'fixed', inset: 0, backgroundColor: 'rgba(15,23,42,0.45)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 100, padding: 16 }}>
          <div style={{ ...cardStyle, width: '100%', maxWidth: 460, padding: 24, display: 'flex', flexDirection: 'column', gap: 12 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <h3 style={{ margin: 0, fontSize: '16px', fontWeight: 700, color: '#0f172a' }}>{inspectedMember.fullName}</h3>
              <button type="button" onClick={() => setInspectedMember(null)} style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#64748b' }}><X size={18} /></button>
            </div>
            <div style={{ fontSize: '12px', color: '#64748b' }}>{inspectedMember.email} · {formatLabel(inspectedMember.status)}</div>
            <div style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a', marginTop: 4 }}>Effective Capabilities</div>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              {(inspectedMember.effectivePermissions || []).length === 0 ? (
                <span style={{ fontSize: '12px', color: '#94a3b8' }}>No capabilities assigned.</span>
              ) : (
                inspectedMember.effectivePermissions.map((code) => (
                  <span key={code} style={{ backgroundColor: '#eef2ff', color: '#4f46e5', padding: '3px 8px', borderRadius: 6, fontSize: '11px', fontWeight: 600 }}>
                    {code}
                  </span>
                ))
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
