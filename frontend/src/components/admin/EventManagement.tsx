import type { Division, Field, EventPackage, EventRegistration } from "../../types";
import type { LucideIcon } from "lucide-react";
import React, { useState, useEffect, useRef } from 'react';
import { Calendar, MapPin, Plus, Trash2, Users, Trophy, Edit3, ChevronDown, ChevronUp, Check, X, Image, Copy, Tent, Award, Download } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { cn } from '../../lib/utils';
import { api } from '../../lib/apiService';
import { API_URL as API } from '../../lib/api';
import { useLanguage } from '../../lib/LanguageContext';
import { useToast } from '../../hooks/useToast';

interface TournamentEvent {
  id: number; name: string; nameFr?: string; description?: string; descriptionFr?: string; location?: string; address?: string;
  city?: string; provinceState?: string; startDate: string; endDate: string;
  registrationDeadline?: string; format: string; status: string; maxTeams?: number;
  entryFee?: number; bannerUrl?: string; createdAt: string; eventType?: string;
  divisions?: Division[]; fields?: Field[]; packages?: EventPackage[]; registrations?: EventRegistration[]; playerRegistrations?: EventRegistration[]; registeredTeams?: number; registeredPlayers?: number;
}

// Pre-built event templates
const EVENT_TEMPLATES: Record<string, Partial<typeof EMPTY_FORM>> = {
  CAMP: {
    eventType: 'CAMP', format: '7v7', status: 'DRAFT',
    description: 'Intensive training camp focused on skill development, position coaching, and competitive drills.',
  },
  TOURNAMENT: {
    eventType: 'TOURNAMENT', format: '7v7', status: 'DRAFT',
    description: '7v7 Boys & Flag Girls — Competitive tournament with pool play into single-elimination brackets.',
  },
  SHOWCASE: {
    eventType: 'SHOWCASE', format: '7v7', status: 'DRAFT',
    description: 'Player showcase event for exposure to scouts and recruiters.',
  },
  COMBINE: {
    eventType: 'COMBINE', format: '7v7', status: 'DRAFT',
    description: 'Athletic testing and position drills for all prospects.',
  },
};

const EMPTY_FORM = { name: '', nameFr: '', description: '', descriptionFr: '', location: '', city: '', provinceState: '', startDate: '', endDate: '', registrationDeadline: '', format: '7v7', status: 'DRAFT', eventType: 'TOURNAMENT', maxTeams: '', entryFee: '', bannerUrl: '' };

export default function EventManagement() {
  const { t } = useLanguage();
  const [events, setEvents] = useState<TournamentEvent[]>([]);
  const [loading, setLoading] = useState(true);
  const [expandedId, setExpandedId] = useState<number | null>(null);
  const [showCreate, setShowCreate] = useState(false);
  const [form, setForm] = useState({ ...EMPTY_FORM });
  const [divForm, setDivForm] = useState({ name: '', nameFr: '', ageGroup: '', maxTeams: '', format: '' });
  const [fieldForm, setFieldForm] = useState({ name: '', location: '', capacity: '', surfaceType: 'GRASS' });
  const [pkgForm, setPkgForm] = useState({ name: '', nameFr: '', price: '', description: '', descriptionFr: '', scope: 'TEAM' as string });
  const [saving, setSaving] = useState(false);
  const [editingEventId, setEditingEventId] = useState<number | null>(null);
  const [editingPkgId, setEditingPkgId] = useState<number | null>(null);
  const [editPkgForm, setEditPkgForm] = useState({ name: '', nameFr: '', price: '', description: '', descriptionFr: '' });
  const [editForm, setEditForm] = useState({ name: '', nameFr: '', description: '', descriptionFr: '', location: '', address: '', city: '', provinceState: '', startDate: '', endDate: '', registrationDeadline: '', format: '7v7', eventType: 'TOURNAMENT', maxTeams: '', entryFee: '' });
  const bannerRef = useRef<HTMLInputElement>(null);
  const editBannerRef = useRef<HTMLInputElement>(null);
  const { showToast, ToastOverlay } = useToast();
  const [confirmDeleteId, setConfirmDeleteId] = useState<number | null>(null);

  const fetchEvents = async () => {
    setLoading(true);
    try {
      const data: TournamentEvent[] = await api.events.getAll();
      setEvents(data);
    } catch (err) { console.warn('Failed to load events:', (err as Error).message); }
    setLoading(false);
  };

  useEffect(() => { fetchEvents(); }, []);

  const fetchEventDetail = async (id: number) => {
    try {
      const detail: TournamentEvent = await api.events.getById(id);
      setEvents(prev => prev.map(e => e.id === id ? { ...e, ...detail } : e));
    } catch (err) { console.warn('Failed to load event detail:', (err as Error).message); }
  };

  const toggleExpand = (id: number) => {
    if (expandedId === id) { setExpandedId(null); return; }
    setExpandedId(id);
    fetchEventDetail(id);
  };

  const applyTemplate = (templateKey: string) => {
    const template = EVENT_TEMPLATES[templateKey];
    if (template) setForm(prev => ({ ...prev, ...template }));
  };

  const handleBannerUpload = async (file: File | undefined, isEdit?: boolean, eventId?: number) => {
    if (!file) return;
    const formData = new FormData();
    formData.append('file', file);
    try {
      const { url } = await api.uploads.image(formData);
      // Prepend backend base for presigned/proxy URLs
      const baseUrl = API?.replace('/api', '') || '';
      const bannerUrl = url.startsWith('/api/') ? `${baseUrl}${url}` : url;

      if (isEdit && eventId) {
        await api.events.update(eventId, { bannerUrl });
        fetchEventDetail(eventId);
        fetchEvents();
      } else {
        setForm(prev => ({ ...prev, bannerUrl }));
      }
    } catch (e) {
      showToast('Failed to upload banner image', 'error');
    }
  };

  const handleCreate = async () => {
    setSaving(true);
    try {
      await api.events.create({
        ...form,
        maxTeams: form.maxTeams ? parseInt(form.maxTeams) : null,
        entryFee: form.entryFee ? parseFloat(form.entryFee) : null,
      });
      setShowCreate(false); setForm({ ...EMPTY_FORM }); showToast('Event created'); fetchEvents();
    } catch (err) { console.warn('Failed to create event:', (err as Error).message); }
    setSaving(false);
  };

  const updateStatus = async (id: number, status: string) => {
    await api.events.update(id, { status });
    fetchEvents();
  };

  const startEditEvent = (event: TournamentEvent) => {
    setEditingEventId(event.id);
    setEditForm({
      name: event.name || '', nameFr: event.nameFr || '', description: event.description || '', descriptionFr: event.descriptionFr || '',
      location: event.location || '',
      address: event.address || '', city: event.city || '', provinceState: event.provinceState || '', startDate: event.startDate || '',
      endDate: event.endDate || '', registrationDeadline: event.registrationDeadline || '',
      format: event.format || '7v7', eventType: event.eventType || 'TOURNAMENT',
      maxTeams: event.maxTeams?.toString() || '', entryFee: event.entryFee?.toString() || '',
    });
  };

  const saveEventEdit = async (id: number) => {
    setSaving(true);
    const payload: Record<string, unknown> = { ...editForm };
    if (payload.maxTeams) payload.maxTeams = parseInt(payload.maxTeams as string);
    else delete payload.maxTeams;
    if (payload.entryFee) payload.entryFee = parseFloat(payload.entryFee as string);
    else delete payload.entryFee;
    await api.events.update(id, payload);
    setEditingEventId(null);
    showToast('Changes saved');
    fetchEvents();
    const expanded = id;
    setTimeout(() => { setExpandedId(expanded); fetchEventDetail(expanded); }, 300);
    setSaving(false);
  };

  const deleteEvent = async (id: number) => {
    await api.events.delete(id);
    setExpandedId(null);
    setConfirmDeleteId(null);
    showToast('Event deleted');
    fetchEvents();
  };

  const addDivision = async (eventId: number) => {
    await api.events.addDivision(eventId, { ...divForm, maxTeams: divForm.maxTeams ? parseInt(divForm.maxTeams) : null });
    setDivForm({ name: '', nameFr: '', ageGroup: '', maxTeams: '', format: '' });
    fetchEventDetail(eventId);
  };

  const deleteDivision = async (divisionId: number, eventId: number) => {
    await api.events.deleteDivision(divisionId);
    fetchEventDetail(eventId);
  };

  const addField = async (eventId: number) => {
    await api.events.addField(eventId, { ...fieldForm, capacity: fieldForm.capacity ? parseInt(fieldForm.capacity) : null });
    setFieldForm({ name: '', location: '', capacity: '', surfaceType: 'GRASS' });
    fetchEventDetail(eventId);
  };

  const deleteField = async (fieldId: number, eventId: number) => {
    await api.events.deleteField(fieldId);
    fetchEventDetail(eventId);
  };

  const updateRegStatus = async (regId: number, status: string, eventId: number) => {
    await api.events.updateRegistrationStatus(regId, { status });
    fetchEventDetail(eventId);
  };

  const updatePlayerRegStatus = async (regId: number, status: string, eventId: number) => {
    await api.events.updatePlayerRegistrationStatus(regId, { status });
    fetchEventDetail(eventId);
    if (status === 'APPROVED') {
      showToast('Registration approved — notification email sent to player');
    } else if (status === 'REJECTED') {
      showToast('Registration rejected — notification email sent to player');
    }
  };

  const addPackage = async (eventId: number) => {
    await api.events.addPackage(eventId, { ...pkgForm, price: pkgForm.price ? parseFloat(pkgForm.price) : 0 });
    setPkgForm({ name: '', nameFr: '', price: '', description: '', descriptionFr: '', scope: 'TEAM' });
    fetchEventDetail(eventId);
  };

  const startEditPackage = (pkg: EventPackage) => {
    setEditingPkgId(pkg.id);
    setEditPkgForm({ name: pkg.name || '', nameFr: pkg.nameFr || '', price: String(pkg.price || ''), description: pkg.description || '', descriptionFr: pkg.descriptionFr || '' });
  };

  const saveEditPackage = async (packageId: number, eventId: number) => {
    await api.events.updatePackage(packageId, { ...editPkgForm, price: editPkgForm.price ? parseFloat(editPkgForm.price) : 0 });
    setEditingPkgId(null);
    fetchEventDetail(eventId);
  };

  const deletePackage = async (pkgId: number, eventId: number) => {
    await api.events.deletePackage(pkgId);
    fetchEventDetail(eventId);
  };

  const duplicateEvent = async (event: TournamentEvent) => {
    setSaving(true);
    try {
      const newEvent: TournamentEvent = await api.events.create({
        name: `${event.name} (Copy)`,
        nameFr: event.nameFr ? `${event.nameFr} (Copie)` : undefined,
        description: event.description, descriptionFr: event.descriptionFr,
        location: event.location,
        city: event.city, provinceState: event.provinceState,
        startDate: event.startDate, endDate: event.endDate,
        registrationDeadline: event.registrationDeadline,
        format: event.format, status: 'DRAFT',
        eventType: event.eventType, maxTeams: event.maxTeams,
        entryFee: event.entryFee, bannerUrl: event.bannerUrl,
      });
      // Clone divisions
      if (event.divisions) {
        for (const d of event.divisions) {
          await api.events.addDivision(newEvent.id, { name: d.name, ageGroup: d.ageGroup, maxTeams: d.maxTeams });
        }
      }
      // Clone packages
      if (event.packages) {
        for (const p of event.packages) {
          await api.events.addPackage(newEvent.id, { name: p.name, price: p.price, description: p.description, includes: p.includes });
        }
      }
      fetchEvents();
    } catch (err) { console.warn('Failed to duplicate event:', (err as Error).message); }
    setSaving(false);
  };

  const statusColors: Record<string, string> = {
    DRAFT: 'bg-zinc-700 text-zinc-300',
    PUBLISHED: 'bg-green-500/20 text-green-400 border border-green-500/30',
    REGISTRATION_CLOSED: 'bg-orange-500/20 text-orange-400 border border-orange-500/30',
    IN_PROGRESS: 'bg-blue-500/20 text-blue-400 border border-blue-500/30',
    COMPLETED: 'bg-purple-500/20 text-purple-400 border border-purple-500/30',
    CANCELLED: 'bg-red-500/20 text-red-400 border border-red-500/30',
  };

  const typeIcons: Record<string, LucideIcon> = { CAMP: Tent, TOURNAMENT: Trophy, SHOWCASE: Award, COMBINE: Users };

  if (loading) return <div className="flex justify-center py-16"><div className="w-7 h-7 border-2 border-yellow-500/20 border-t-yellow-500 rounded-full animate-spin" /></div>;

  return (
    <div className="space-y-6">
      {/* Premium Page Header */}
      <motion.div
        initial={{ opacity: 0, y: -10 }}
        animate={{ opacity: 1, y: 0 }}
        className="flex items-center justify-between"
      >
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 bg-pink-500/10 border border-pink-500/20 rounded-xl flex items-center justify-center">
            <Calendar className="w-5 h-5 text-pink-400" />
          </div>
          <div>
            <h3 className="text-lg font-black text-white italic uppercase tracking-tighter">Events & Tournaments</h3>
            <p className="text-[10px] text-zinc-500 mt-0.5">Create, manage, and track event registrations</p>
          </div>
        </div>
        <div className="flex gap-2">
          <button onClick={() => api.admin.exportRegistrations()} className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-zinc-400 bg-zinc-900/80 hover:bg-zinc-800 border border-zinc-800/60 rounded-xl transition-all hover:text-white hover:border-zinc-700"><Download className="w-3.5 h-3.5" /> Export</button>
          <button onClick={() => setShowCreate(!showCreate)} className="flex items-center gap-2 px-4 py-2 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 transition-all shadow-[0_0_20px_rgba(234,179,8,0.15)] hover:shadow-[0_0_30px_rgba(234,179,8,0.25)]">
            <Plus className="w-4 h-4" /> New Event
          </button>
        </div>
      </motion.div>

      {ToastOverlay}

      {/* Create Form */}
      {showCreate && (
        <motion.div
          initial={{ opacity: 0, y: -10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.25 }}
          className="bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl p-6 space-y-4"
        >
          <div className="flex items-center justify-between">
            <h4 className="text-sm font-black text-white uppercase tracking-widest">Create Event</h4>
            {/* Template buttons */}
            <div className="flex gap-2 items-center">
              <span className="text-[10px] text-zinc-600 uppercase font-bold mr-1">Templates:</span>
              {Object.keys(EVENT_TEMPLATES).map(key => (
                <button key={key} onClick={() => applyTemplate(key)}
                  className={cn("px-3 py-1 rounded-full text-[10px] font-bold uppercase tracking-widest transition-all",
                    form.eventType === key ? "bg-yellow-500 text-black shadow-[0_0_12px_rgba(234,179,8,0.2)]" : "bg-zinc-800/80 text-zinc-500 hover:text-white hover:bg-zinc-700/80 border border-zinc-700/50")}>
                  {key}
                </button>
              ))}
            </div>
          </div>

          {/* Banner Upload */}
          <div>
            <input ref={bannerRef} type="file" accept="image/*" className="hidden" onChange={e => handleBannerUpload(e.target.files?.[0])} />
            {form.bannerUrl ? (
              <div className="relative h-32 rounded-xl overflow-hidden group">
                <img src={form.bannerUrl} alt="Banner" className="w-full h-full object-cover" />
                <div className="absolute inset-0 bg-black/40 opacity-0 group-hover:opacity-100 transition-all flex items-center justify-center gap-3">
                  <button onClick={() => bannerRef.current?.click()} className="px-3 py-1.5 bg-zinc-100/20 backdrop-blur-md text-white text-xs font-bold rounded-lg">Change</button>
                  <button onClick={() => setForm({ ...form, bannerUrl: '' })} className="px-3 py-1.5 bg-red-500/20 backdrop-blur-md text-red-400 text-xs font-bold rounded-lg">Remove</button>
                </div>
              </div>
            ) : (
              <button onClick={() => bannerRef.current?.click()}
                className="w-full h-24 border-2 border-dashed border-zinc-700/60 rounded-xl flex items-center justify-center gap-2 text-zinc-500 hover:border-pink-500/30 hover:text-pink-400 transition-all bg-zinc-900/30">
                <Image className="w-5 h-5" /> Upload Event Banner
              </button>
            )}
          </div>

          {/* --- Section: Event Identity --- */}
          <div className="space-y-3">
            <div className="flex items-center gap-2">
              <div className="w-1 h-4 bg-yellow-500/40 rounded-full" />
              <div>
                <h5 className="text-[11px] font-bold text-zinc-300 uppercase tracking-widest">{t('event.section.identity')}</h5>
                <p className="text-[10px] text-zinc-600">{t('event.section.identity_desc')}</p>
              </div>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('event.field.name')} *</label>
                <input placeholder={t('event.field.name')} value={form.name} onChange={e => setForm({ ...form, name: e.target.value })} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors placeholder:text-zinc-600" />
              </div>
              <div>
                <label className="text-[10px] text-blue-400/50 uppercase font-bold tracking-wider mb-1 block flex items-center gap-1">FR <span className="text-zinc-600 normal-case tracking-normal font-normal">optional</span></label>
                <input placeholder={t('event.field.name_fr')} value={form.nameFr} onChange={e => setForm({ ...form, nameFr: e.target.value })} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors placeholder:text-blue-400/30" />
              </div>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <select value={form.eventType} onChange={e => setForm({ ...form, eventType: e.target.value })} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors">
                <option value="TOURNAMENT">{t('event_type.tournament')}</option>
                <option value="CAMP">{t('event_type.camp')}</option>
                <option value="SHOWCASE">{t('event_type.showcase')}</option>
                <option value="COMBINE">{t('event_type.combine')}</option>
              </select>
              <select value={form.format} onChange={e => setForm({ ...form, format: e.target.value })} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors">
                <option value="7v7">7v7</option>
                <option value="5v5">5v5</option>
                <option value="11v11">11v11</option>
              </select>
            </div>
          </div>

          <div className="border-t border-zinc-800/30" />

          {/* --- Section: Location --- */}
          <div className="space-y-3">
            <div className="flex items-center gap-2">
              <div className="w-1 h-4 bg-pink-500/40 rounded-full" />
              <div>
                <h5 className="text-[11px] font-bold text-zinc-300 uppercase tracking-widest">{t('event.section.location')}</h5>
                <p className="text-[10px] text-zinc-600">{t('event.section.location_desc')}</p>
              </div>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <input placeholder={t('event.field.location')} value={form.location} onChange={e => setForm({ ...form, location: e.target.value })} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors placeholder:text-zinc-600" />
              <input placeholder={t('event.field.address')} value={(form as Record<string, unknown>).address || ''} onChange={e => setForm({ ...form, address: e.target.value } as Record<string, unknown>)} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors placeholder:text-zinc-600" />
              <input placeholder={t('event.field.city')} value={form.city} onChange={e => setForm({ ...form, city: e.target.value })} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors placeholder:text-zinc-600" />
              <input placeholder={t('event.field.province')} value={form.provinceState} onChange={e => setForm({ ...form, provinceState: e.target.value })} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors placeholder:text-zinc-600" />
            </div>
          </div>

          <div className="border-t border-zinc-800/30" />

          {/* --- Section: Dates & Schedule --- */}
          <div className="space-y-3">
            <div className="flex items-center gap-2">
              <div className="w-1 h-4 bg-blue-500/40 rounded-full" />
              <div>
                <h5 className="text-[11px] font-bold text-zinc-300 uppercase tracking-widest">{t('event.section.schedule')}</h5>
                <p className="text-[10px] text-zinc-600">{t('event.section.schedule_desc')}</p>
              </div>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('event.field.start_date')} *</label>
                <input type="date" value={form.startDate} onChange={e => setForm({ ...form, startDate: e.target.value })} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors" />
              </div>
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('event.field.end_date')} *</label>
                <input type="date" value={form.endDate} onChange={e => setForm({ ...form, endDate: e.target.value })} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors" />
              </div>
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('event.field.reg_deadline')}</label>
                <input type="date" value={form.registrationDeadline} onChange={e => setForm({ ...form, registrationDeadline: e.target.value })} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors" />
              </div>
            </div>
          </div>

          <div className="border-t border-zinc-800/30" />

          {/* --- Section: Configuration --- */}
          <div className="space-y-3">
            <div className="flex items-center gap-2">
              <div className="w-1 h-4 bg-emerald-500/40 rounded-full" />
              <div>
                <h5 className="text-[11px] font-bold text-zinc-300 uppercase tracking-widest">{t('event.section.details')}</h5>
                <p className="text-[10px] text-zinc-600">{t('event.section.details_desc')}</p>
              </div>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <input type="number" placeholder={t('event.field.max_teams')} value={form.maxTeams} onChange={e => setForm({ ...form, maxTeams: e.target.value })} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors placeholder:text-zinc-600" />
              <input type="number" step="0.01" placeholder={t('event.field.entry_fee')} value={form.entryFee} onChange={e => setForm({ ...form, entryFee: e.target.value })} className="bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none transition-colors placeholder:text-zinc-600" />
            </div>
          </div>

          <div className="border-t border-zinc-800/30" />

          {/* --- Section: Description (bilingual) --- */}
          <div className="space-y-3">
            <div className="flex items-center gap-2">
              <div className="w-1 h-4 bg-purple-500/40 rounded-full" />
              <div>
                <h5 className="text-[11px] font-bold text-zinc-300 uppercase tracking-widest">{t('event.section.description')}</h5>
                <p className="text-[10px] text-zinc-600">{t('event.section.description_desc')}</p>
              </div>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              <div>
                <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">EN</label>
                <textarea placeholder={t('event.field.description')} value={form.description} onChange={e => setForm({ ...form, description: e.target.value })} rows={3} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none resize-none transition-colors placeholder:text-zinc-600" />
              </div>
              <div>
                <label className="text-[10px] text-blue-400/50 uppercase font-bold tracking-wider mb-1 block flex items-center gap-1">FR <span className="text-zinc-600 normal-case tracking-normal font-normal">optional</span></label>
                <textarea placeholder={t('event.field.description_fr')} value={form.descriptionFr} onChange={e => setForm({ ...form, descriptionFr: e.target.value })} rows={3} className="w-full bg-zinc-900/60 border border-zinc-800/60 rounded-xl px-4 py-2.5 text-white text-sm focus:border-yellow-500/60 outline-none resize-none transition-colors placeholder:text-blue-400/30" />
              </div>
            </div>
          </div>
          <div className="flex gap-3 pt-2">
            <button onClick={handleCreate} disabled={saving || !form.name || !form.startDate || !form.endDate} className="px-5 py-2 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-40 shadow-[0_0_20px_rgba(234,179,8,0.15)] hover:shadow-[0_0_30px_rgba(234,179,8,0.25)]">
              {saving ? 'Creating...' : 'Create Event'}
            </button>
            <button onClick={() => setShowCreate(false)} className="px-5 py-2 bg-zinc-800/60 text-zinc-400 font-bold uppercase text-xs tracking-widest rounded-xl hover:text-white hover:bg-zinc-700/60 border border-zinc-700/40 transition-all">Cancel</button>
          </div>
        </motion.div>
      )}

      {/* Event List — grouped by status */}
      {events.length === 0 ? (
        <div className="text-center py-20">
          <div className="w-16 h-16 bg-zinc-800/50 border border-zinc-700/30 rounded-2xl flex items-center justify-center mx-auto mb-4">
            <Calendar className="w-8 h-8 text-zinc-600" />
          </div>
          <p className="text-zinc-500 text-sm">No events yet. Create your first tournament!</p>
        </div>
      ) : (
        <div className="space-y-8">
          {[
            { label: 'Live & Active', statuses: ['PUBLISHED', 'IN_PROGRESS', 'REGISTRATION_CLOSED'], color: 'text-green-400', dot: 'bg-green-500' },
            { label: 'Drafts & Upcoming', statuses: ['DRAFT'], color: 'text-zinc-400', dot: 'bg-zinc-500' },
            { label: 'Past & Archived', statuses: ['COMPLETED', 'CANCELLED'], color: 'text-zinc-600', dot: 'bg-zinc-700' },
          ].map(group => {
            const groupEvents = events.filter(e => group.statuses.includes(e.status));
            if (groupEvents.length === 0) return null;
            return (
              <div key={group.label}>
                <div className="flex items-center gap-2 mb-4">
                  <div className={`w-1.5 h-1.5 rounded-full ${group.dot}`} />
                  <h4 className={`text-[11px] font-black uppercase tracking-widest ${group.color}`}>{group.label}</h4>
                  <span className="text-[10px] text-zinc-600 font-medium bg-zinc-800/50 px-2 py-0.5 rounded-full">{groupEvents.length}</span>
                </div>
                <div className="space-y-3">
          {groupEvents.map((event, eventIdx) => {
            const Icon = typeIcons[event.eventType || 'TOURNAMENT'] || Trophy;
            const statusTint = event.status === 'PUBLISHED' || event.status === 'IN_PROGRESS' ? 'bg-green-500/5' : event.status === 'DRAFT' ? 'bg-yellow-500/5' : event.status === 'CANCELLED' ? 'bg-red-500/5' : '';
            return (
            <motion.div
              key={event.id}
              initial={{ opacity: 0, y: 12 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.25, delay: eventIdx * 0.05 }}
              className={cn("bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50 rounded-2xl overflow-hidden hover:shadow-lg hover:shadow-black/20 transition-shadow", statusTint)}
            >
              {/* Event Header — clean card */}
              <button onClick={() => toggleExpand(event.id)} className="w-full flex items-center gap-4 p-4 md:p-5 text-left hover:bg-zinc-800/20 transition-all group">
                {event.bannerUrl ? (
                  <div className="w-12 h-12 rounded-xl overflow-hidden border border-zinc-700/50 shrink-0">
                    <img src={event.bannerUrl} alt="" className="w-full h-full object-cover" />
                  </div>
                ) : (
                  <div className="w-12 h-12 rounded-xl bg-pink-500/8 border border-pink-500/15 flex items-center justify-center shrink-0">
                    <Icon className="w-5 h-5 text-pink-400" />
                  </div>
                )}
                <div className="flex-1 min-w-0">
                  <div className="flex items-center gap-2.5 flex-wrap">
                    <h4 className="text-white font-bold text-sm truncate">{event.name}</h4>
                    <span className={cn('px-2 py-0.5 rounded-md text-[8px] font-black uppercase tracking-wider shrink-0', statusColors[event.status] || 'bg-zinc-700 text-zinc-300')}>{event.status.replace(/_/g, ' ')}</span>
                  </div>
                  <div className="flex items-center gap-2 text-[11px] text-zinc-500 mt-1">
                    <span className="flex items-center gap-1"><Calendar className="w-3 h-3 text-zinc-600" /> {event.startDate}</span>
                    <span className="text-zinc-700">&mdash;</span>
                    <span>{event.endDate}</span>
                    {event.city && <><span className="text-zinc-700">|</span><span className="flex items-center gap-1"><MapPin className="w-3 h-3 text-zinc-600" /> {event.city}</span></>}
                  </div>
                </div>
                <div className="flex items-center gap-3 shrink-0">
                  <div className="hidden md:flex items-center gap-2 text-[10px] text-zinc-600">
                    <span>{event.format}</span>
                    {event.eventType && <><span>&middot;</span><span>{event.eventType}</span></>}
                  </div>
                  <motion.div
                    animate={{ rotate: expandedId === event.id ? 180 : 0 }}
                    transition={{ duration: 0.2 }}
                    className="w-7 h-7 rounded-lg bg-zinc-800/50 flex items-center justify-center group-hover:bg-zinc-700/50 transition-colors"
                  >
                    <ChevronDown className="w-4 h-4 text-zinc-500"/>
                  </motion.div>
                </div>
              </button>

              {/* Expanded Detail */}
              <AnimatePresence initial={false}>
              {expandedId === event.id && (
                <motion.div
                  initial={{ opacity: 0, height: 0 }}
                  animate={{ opacity: 1, height: 'auto' }}
                  exit={{ opacity: 0, height: 0 }}
                  transition={{ duration: 0.25, ease: [0.4, 0, 0.2, 1] }}
                  className="overflow-hidden"
                >
                <div className="border-t border-zinc-800/40 p-5 md:p-6 space-y-6 bg-zinc-950/20">
                  {/* Banner + Action Bar */}
                  <div className="flex flex-col md:flex-row gap-4">
                    {/* Banner preview/upload */}
                    <div className="flex-1">
                      <input ref={editBannerRef} type="file" accept="image/*" className="hidden" onChange={e => handleBannerUpload(e.target.files?.[0], true, event.id)} />
                      {event.bannerUrl ? (
                        <div className="relative h-32 rounded-xl overflow-hidden group">
                          <img src={event.bannerUrl} alt="Banner" className="w-full h-full object-cover" />
                          <div className="absolute inset-0 bg-black/40 opacity-0 group-hover:opacity-100 transition-all flex items-center justify-center">
                            <button onClick={() => editBannerRef.current?.click()} className="px-3 py-1.5 bg-zinc-100/20 backdrop-blur-md text-white text-xs font-bold rounded-lg">Change Banner</button>
                          </div>
                        </div>
                      ) : (
                        <button onClick={() => editBannerRef.current?.click()}
                          className="w-full h-20 border-2 border-dashed border-zinc-700/40 rounded-xl flex items-center justify-center gap-2 text-zinc-600 hover:border-pink-500/30 hover:text-pink-400 transition-all text-xs bg-zinc-900/20">
                          <Image className="w-4 h-4" /> Add Event Banner
                        </button>
                      )}
                    </div>
                  </div>

                  {/* Actions Toolbar */}
                  <div className="flex flex-wrap gap-2 items-center">
                    {event.status === 'PUBLISHED' ? (
                      <button onClick={() => updateStatus(event.id, 'DRAFT')}
                        className="px-4 py-1.5 rounded-xl text-[10px] font-bold uppercase tracking-widest bg-orange-500/10 text-orange-400 border border-orange-500/20 hover:bg-orange-500/20 transition-all">
                        Unpublish
                      </button>
                    ) : (
                      <button onClick={() => updateStatus(event.id, 'PUBLISHED')}
                        className="px-4 py-1.5 rounded-xl text-[10px] font-bold uppercase tracking-widest bg-green-500/10 text-green-400 border border-green-500/20 hover:bg-green-500/20 transition-all">
                        Publish
                      </button>
                    )}
                    <button onClick={() => editingEventId === event.id ? setEditingEventId(null) : startEditEvent(event)}
                      className="px-3 py-1.5 rounded-xl text-[10px] font-bold uppercase tracking-widest bg-yellow-500/10 text-yellow-500 border border-yellow-500/20 hover:bg-yellow-500/20 transition-all flex items-center gap-1">
                      <Edit3 className="w-3 h-3" /> {editingEventId === event.id ? 'Cancel Edit' : 'Edit Details'}
                    </button>
                    <button onClick={() => duplicateEvent(event)} disabled={saving}
                      className="px-3 py-1.5 rounded-xl text-[10px] font-bold uppercase tracking-widest bg-blue-500/10 text-blue-400 border border-blue-500/20 hover:bg-blue-500/20 transition-all flex items-center gap-1">
                      <Copy className="w-3 h-3" /> Duplicate
                    </button>
                    {confirmDeleteId === event.id ? (
                      <div className="ml-auto flex items-center gap-2 bg-red-500/5 border border-red-500/20 rounded-xl px-3 py-1.5">
                        <span className="text-[10px] text-red-400">Delete event?</span>
                        <button onClick={() => deleteEvent(event.id)} className="px-3 py-1 bg-red-500 text-white text-[9px] font-bold uppercase rounded-lg hover:bg-red-600 transition-colors">Yes</button>
                        <button onClick={() => setConfirmDeleteId(null)} className="px-3 py-1 bg-zinc-700/60 text-zinc-300 text-[9px] font-bold uppercase rounded-lg hover:bg-zinc-600/60 transition-colors">No</button>
                      </div>
                    ) : (
                      <button onClick={() => setConfirmDeleteId(event.id)} className="ml-auto px-3 py-1.5 rounded-xl text-[10px] font-bold uppercase tracking-widest bg-red-500/10 text-red-400 border border-red-500/20 hover:bg-red-500/20 transition-all flex items-center gap-1">
                        <Trash2 className="w-3 h-3" /> Delete
                      </button>
                    )}
                  </div>

                  {/* Status Flow */}
                  <div className="flex flex-wrap gap-1.5">
                    {['DRAFT', 'PUBLISHED', 'REGISTRATION_CLOSED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'].map(s => (
                      <button key={s} onClick={() => updateStatus(event.id, s)} disabled={event.status === s}
                        className={cn('px-2.5 py-1 rounded-lg text-[9px] font-bold uppercase tracking-wider transition-all', event.status === s ? 'bg-yellow-500 text-black' : 'bg-zinc-800/60 text-zinc-500 hover:text-white border border-zinc-700/30')}
                      >{s.replace(/_/g, ' ')}</button>
                    ))}
                  </div>

                  {/* Inline Edit Form */}
                  {editingEventId === event.id && (
                    <motion.div
                      initial={{ opacity: 0, y: -8 }}
                      animate={{ opacity: 1, y: 0 }}
                      transition={{ duration: 0.2 }}
                      className="bg-zinc-900/60 backdrop-blur-sm border border-yellow-500/15 rounded-2xl p-5 space-y-4"
                    >
                      <p className="text-[10px] text-yellow-500 uppercase font-bold tracking-widest">Editing Event Details</p>

                      {/* Identity */}
                      <div className="space-y-2">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1.5"><span className="w-1 h-3 bg-yellow-500/40 rounded-full inline-block" /> {t('event.section.identity')}</p>
                        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                          <div>
                            <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('event.field.name')} *</label>
                            <input placeholder={t('event.field.name')} value={editForm.name} onChange={e => setEditForm({ ...editForm, name: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" />
                          </div>
                          <div>
                            <label className="text-[10px] text-blue-400/50 uppercase font-bold tracking-wider mb-1 block flex items-center gap-1">FR <span className="text-zinc-600 normal-case tracking-normal font-normal">optional</span></label>
                            <input placeholder={t('event.field.name_fr')} value={editForm.nameFr} onChange={e => setEditForm({ ...editForm, nameFr: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors placeholder:text-blue-400/30" />
                          </div>
                          <select value={editForm.eventType} onChange={e => setEditForm({ ...editForm, eventType: e.target.value })} className="bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors">
                            <option value="TOURNAMENT">{t('event_type.tournament')}</option><option value="CAMP">{t('event_type.camp')}</option><option value="SHOWCASE">{t('event_type.showcase')}</option><option value="COMBINE">{t('event_type.combine')}</option>
                          </select>
                          <select value={editForm.format} onChange={e => setEditForm({ ...editForm, format: e.target.value })} className="bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors">
                            <option value="7v7">7v7</option><option value="5v5">5v5</option><option value="11v11">11v11</option>
                          </select>
                        </div>
                      </div>

                      <div className="border-t border-zinc-800/20" />

                      {/* Location */}
                      <div className="space-y-2">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1.5"><span className="w-1 h-3 bg-pink-500/40 rounded-full inline-block" /> {t('event.section.location')}</p>
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                          <input placeholder={t('event.field.location')} value={editForm.location} onChange={e => setEditForm({ ...editForm, location: e.target.value })} className="bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" />
                          <input placeholder={t('event.field.address')} value={editForm.address} onChange={e => setEditForm({ ...editForm, address: e.target.value })} className="bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" />
                          <input placeholder={t('event.field.city')} value={editForm.city} onChange={e => setEditForm({ ...editForm, city: e.target.value })} className="bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" />
                          <input placeholder={t('event.field.province')} value={editForm.provinceState} onChange={e => setEditForm({ ...editForm, provinceState: e.target.value })} className="bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" />
                        </div>
                      </div>

                      <div className="border-t border-zinc-800/20" />

                      {/* Dates */}
                      <div className="space-y-2">
                        <p className="text-[9px] text-zinc-500 uppercase font-bold tracking-widest flex items-center gap-1.5"><span className="w-1 h-3 bg-blue-500/40 rounded-full inline-block" /> {t('event.section.schedule')}</p>
                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                          <div><label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('event.field.start_date')}</label><input type="date" value={editForm.startDate} onChange={e => setEditForm({ ...editForm, startDate: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" /></div>
                          <div><label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('event.field.end_date')}</label><input type="date" value={editForm.endDate} onChange={e => setEditForm({ ...editForm, endDate: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" /></div>
                          <div><label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">{t('event.field.reg_deadline')}</label><input type="date" value={editForm.registrationDeadline} onChange={e => setEditForm({ ...editForm, registrationDeadline: e.target.value })} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" /></div>
                        </div>
                      </div>

                      <div className="border-t border-zinc-800/20" />

                      {/* Config + Description */}
                      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                        <input type="number" placeholder={t('event.field.max_teams')} value={editForm.maxTeams} onChange={e => setEditForm({ ...editForm, maxTeams: e.target.value })} className="bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" />
                        <input type="number" step="0.01" placeholder={t('event.field.entry_fee')} value={editForm.entryFee} onChange={e => setEditForm({ ...editForm, entryFee: e.target.value })} className="bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none transition-colors" />
                      </div>
                      <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                        <div>
                          <label className="text-[10px] text-zinc-500 uppercase font-bold tracking-wider mb-1 block">EN</label>
                          <textarea placeholder={t('event.field.description')} value={editForm.description} onChange={e => setEditForm({ ...editForm, description: e.target.value })} rows={3} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none resize-none transition-colors" />
                        </div>
                        <div>
                          <label className="text-[10px] text-blue-400/50 uppercase font-bold tracking-wider mb-1 block flex items-center gap-1">FR <span className="text-zinc-600 normal-case tracking-normal font-normal">optional</span></label>
                          <textarea placeholder={t('event.field.description_fr')} value={editForm.descriptionFr} onChange={e => setEditForm({ ...editForm, descriptionFr: e.target.value })} rows={3} className="w-full bg-zinc-800/50 border border-zinc-700/40 rounded-xl px-3 py-2 text-white text-sm focus:border-yellow-500/50 outline-none resize-none transition-colors placeholder:text-blue-400/30" />
                        </div>
                      </div>
                      <div className="flex gap-3 pt-1">
                        <button onClick={() => saveEventEdit(event.id)} disabled={saving || !editForm.name}
                          className="px-5 py-2 bg-yellow-500 text-black font-black uppercase text-xs tracking-widest rounded-xl hover:bg-yellow-400 transition-all disabled:opacity-40 shadow-[0_0_15px_rgba(234,179,8,0.15)] hover:shadow-[0_0_25px_rgba(234,179,8,0.25)]">
                          {saving ? 'Saving...' : 'Save Changes'}
                        </button>
                        <button onClick={() => setEditingEventId(null)} className="px-5 py-2 bg-zinc-800/50 text-zinc-400 font-bold uppercase text-xs tracking-widest rounded-xl hover:text-white border border-zinc-700/30 transition-all">Cancel</button>
                      </div>
                    </motion.div>
                  )}

                  {/* Info */}
                  <div className="grid grid-cols-2 md:grid-cols-5 gap-3 text-sm">
                    <div className="bg-zinc-900/50 border border-zinc-800/40 rounded-xl p-3"><p className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">Type</p><p className="text-white font-bold text-base mt-0.5">{event.eventType || 'EVENT'}</p></div>
                    <div className="bg-zinc-900/50 border border-zinc-800/40 rounded-xl p-3"><p className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">Teams</p><p className="text-white font-bold text-base mt-0.5">{event.registeredTeams ?? 0}{event.maxTeams ? <span className="text-zinc-500">/{event.maxTeams}</span> : ''}</p></div>
                    <div className="bg-zinc-900/50 border border-zinc-800/40 rounded-xl p-3"><p className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">Players</p><p className="text-white font-bold text-base mt-0.5">{event.registeredPlayers ?? 0}</p></div>
                    <div className="bg-zinc-900/50 border border-zinc-800/40 rounded-xl p-3"><p className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">Packages</p><p className="text-white font-bold text-base mt-0.5">{event.packages?.length ?? 0}</p></div>
                    <div className="bg-zinc-900/50 border border-zinc-800/40 rounded-xl p-3"><p className="text-[9px] text-zinc-600 uppercase font-bold tracking-wider">Divisions</p><p className="text-white font-bold text-base mt-0.5">{event.divisions?.length ?? 0}</p></div>
                  </div>

                  {/* Divisions */}
                  <div>
                    <div className="flex items-center gap-2 mb-3">
                      <div className="w-1 h-4 bg-yellow-500/40 rounded-full" />
                      <h5 className="text-[11px] font-bold text-zinc-400 uppercase tracking-widest">Divisions</h5>
                      <span className="text-[10px] text-zinc-600 bg-zinc-800/50 px-1.5 py-0.5 rounded">{event.divisions?.length ?? 0}</span>
                    </div>
                    <div className="space-y-1.5">
                      {event.divisions?.map((d: Division) => (
                        <div key={d.id} className="flex items-center justify-between bg-zinc-900/40 border border-zinc-800/30 rounded-xl px-4 py-2.5 group hover:border-zinc-700/40 transition-colors">
                          <span className="text-white text-sm font-medium">{d.name} {d.ageGroup && <span className="text-zinc-500 font-normal text-xs">({d.ageGroup})</span>}</span>
                          <button onClick={() => deleteDivision(d.id, event.id)} className="text-red-400/60 hover:text-red-400 opacity-0 group-hover:opacity-100 transition-all"><Trash2 className="w-3.5 h-3.5"/></button>
                        </div>
                      ))}
                    </div>
                    <div className="flex gap-2 mt-3">
                      <input placeholder="Division Name" value={divForm.name} onChange={e => setDivForm({...divForm, name: e.target.value})} className="flex-1 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-zinc-600" />
                      <input placeholder="Nom (FR)" value={divForm.nameFr} onChange={e => setDivForm({...divForm, nameFr: e.target.value})} className="flex-1 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-blue-400/30" />
                      <input placeholder="Age Group" value={divForm.ageGroup} onChange={e => setDivForm({...divForm, ageGroup: e.target.value})} className="w-28 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-zinc-600" />
                      <button onClick={() => addDivision(event.id)} disabled={!divForm.name} className="px-3 py-1.5 bg-yellow-500 text-black font-bold text-xs rounded-lg hover:bg-yellow-400 disabled:opacity-40 transition-all shadow-[0_0_10px_rgba(234,179,8,0.1)] hover:shadow-[0_0_15px_rgba(234,179,8,0.2)]"><Plus className="w-3.5 h-3.5"/></button>
                    </div>
                  </div>

                  {/* Fields */}
                  <div>
                    <div className="flex items-center gap-2 mb-3">
                      <div className="w-1 h-4 bg-green-500/40 rounded-full" />
                      <h5 className="text-[11px] font-bold text-zinc-400 uppercase tracking-widest">Fields</h5>
                      <span className="text-[10px] text-zinc-600 bg-zinc-800/50 px-1.5 py-0.5 rounded">{event.fields?.length ?? 0}</span>
                    </div>
                    <div className="space-y-1.5">
                      {event.fields?.map((f: Field) => (
                        <div key={f.id} className="flex items-center justify-between bg-zinc-900/40 border border-zinc-800/30 rounded-xl px-4 py-2.5 group hover:border-zinc-700/40 transition-colors">
                          <span className="text-white text-sm font-medium">{f.name} <span className="text-zinc-500 font-normal text-xs">{f.surfaceType} · Cap: {f.capacity ?? '—'}</span></span>
                          <button onClick={() => deleteField(f.id, event.id)} className="text-red-400/60 hover:text-red-400 opacity-0 group-hover:opacity-100 transition-all"><Trash2 className="w-3.5 h-3.5"/></button>
                        </div>
                      ))}
                    </div>
                    <div className="flex gap-2 mt-3">
                      <input placeholder="Field Name" value={fieldForm.name} onChange={e => setFieldForm({...fieldForm, name: e.target.value})} className="flex-1 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-zinc-600" />
                      <input type="number" placeholder="Capacity" value={fieldForm.capacity} onChange={e => setFieldForm({...fieldForm, capacity: e.target.value})} className="w-24 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-zinc-600" />
                      <button onClick={() => addField(event.id)} disabled={!fieldForm.name} className="px-3 py-1.5 bg-yellow-500 text-black font-bold text-xs rounded-lg hover:bg-yellow-400 disabled:opacity-40 transition-all shadow-[0_0_10px_rgba(234,179,8,0.1)] hover:shadow-[0_0_15px_rgba(234,179,8,0.2)]"><Plus className="w-3.5 h-3.5"/></button>
                    </div>
                  </div>

                  {/* Packages */}
                  <div>
                    <div className="flex items-center gap-2 mb-3">
                      <div className="w-1 h-4 bg-blue-500/40 rounded-full" />
                      <h5 className="text-[11px] font-bold text-zinc-400 uppercase tracking-widest">Packages</h5>
                      <span className="text-[10px] text-zinc-600 bg-zinc-800/50 px-1.5 py-0.5 rounded">{event.packages?.length ?? 0}</span>
                    </div>
                    <div className="space-y-1.5">
                      {event.packages?.map(( p: EventPackage) => (
                        editingPkgId === p.id ? (
                          <div key={p.id} className="bg-zinc-900/50 border border-zinc-800/30 rounded-xl px-4 py-3 space-y-2">
                            <div className="flex gap-2 flex-wrap">
                              <input value={editPkgForm.name} onChange={e => setEditPkgForm({...editPkgForm, name: e.target.value})} placeholder="Name" className="flex-1 bg-zinc-800/40 border border-zinc-700/30 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors" />
                              <input value={editPkgForm.nameFr} onChange={e => setEditPkgForm({...editPkgForm, nameFr: e.target.value})} placeholder="Nom (FR)" className="flex-1 bg-zinc-800/40 border border-zinc-700/30 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-blue-400/30" />
                              <input type="number" step="0.01" value={editPkgForm.price} onChange={e => setEditPkgForm({...editPkgForm, price: e.target.value})} placeholder="Price" className="w-24 bg-zinc-800/40 border border-zinc-700/30 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors" />
                            </div>
                            <div className="flex gap-2 flex-wrap">
                              <input value={editPkgForm.description} onChange={e => setEditPkgForm({...editPkgForm, description: e.target.value})} placeholder="Description" className="flex-1 bg-zinc-800/40 border border-zinc-700/30 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors" />
                              <input value={editPkgForm.descriptionFr} onChange={e => setEditPkgForm({...editPkgForm, descriptionFr: e.target.value})} placeholder="Description (FR)" className="flex-1 bg-zinc-800/40 border border-zinc-700/30 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-blue-400/30" />
                            </div>
                            <div className="flex gap-2 justify-end">
                              <button onClick={() => setEditingPkgId(null)} className="px-3 py-1 text-zinc-500 text-xs font-bold uppercase hover:text-white transition-colors">Cancel</button>
                              <button onClick={() => saveEditPackage(p.id, event.id)} className="px-3 py-1 bg-yellow-500 text-black text-xs font-bold rounded-lg hover:bg-yellow-400 transition-all shadow-[0_0_10px_rgba(234,179,8,0.1)]">Save</button>
                            </div>
                          </div>
                        ) : (
                          <div key={p.id} className="flex items-center justify-between bg-zinc-900/40 border border-zinc-800/30 rounded-xl px-4 py-2.5 group hover:border-zinc-700/40 transition-colors">
                            <div className="flex items-center gap-2">
                              <span className="text-yellow-500/80 font-bold text-sm">${p.price}</span>
                              <span className="text-zinc-600">-</span>
                              <span className="text-white text-sm font-medium">{p.name}</span>
                              {p.nameFr && <span className="text-blue-400/50 text-xs font-normal">({p.nameFr})</span>}
                              {p.description && <span className="text-zinc-500 font-normal text-xs ml-1">{p.description}</span>}
                            </div>
                            <div className="flex items-center gap-2">
                              <button onClick={() => startEditPackage(p)} className="text-zinc-600 hover:text-yellow-400 opacity-0 group-hover:opacity-100 transition-all"><Edit3 className="w-3.5 h-3.5"/></button>
                              <button onClick={() => deletePackage(p.id, event.id)} className="text-red-400/60 hover:text-red-400 opacity-0 group-hover:opacity-100 transition-all"><Trash2 className="w-3.5 h-3.5"/></button>
                            </div>
                          </div>
                        )
                      ))}
                    </div>
                    <div className="flex gap-2 mt-3 flex-wrap">
                      <input placeholder="Package Name" value={pkgForm.name} onChange={e => setPkgForm({...pkgForm, name: e.target.value})} className="flex-1 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-zinc-600" />
                      <input placeholder="Nom (FR)" value={pkgForm.nameFr} onChange={e => setPkgForm({...pkgForm, nameFr: e.target.value})} className="flex-1 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-blue-400/30" />
                      <input type="number" step="0.01" placeholder="Price" value={pkgForm.price} onChange={e => setPkgForm({...pkgForm, price: e.target.value})} className="w-24 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-zinc-600" />
                      <select value={pkgForm.scope} onChange={e => setPkgForm({...pkgForm, scope: e.target.value})} className="w-24 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-2 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors">
                        <option value="TEAM">Team</option>
                        <option value="PLAYER">Player</option>
                      </select>
                      <input placeholder="Description" value={pkgForm.description} onChange={e => setPkgForm({...pkgForm, description: e.target.value})} className="flex-1 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-zinc-600" />
                      <input placeholder="Description (FR)" value={pkgForm.descriptionFr} onChange={e => setPkgForm({...pkgForm, descriptionFr: e.target.value})} className="flex-1 bg-zinc-900/50 border border-zinc-800/40 rounded-lg px-3 py-1.5 text-white text-xs outline-none focus:border-yellow-500/50 transition-colors placeholder:text-blue-400/30" />
                      <button onClick={() => addPackage(event.id)} disabled={!pkgForm.name || !pkgForm.price} className="px-3 py-1.5 bg-yellow-500 text-black font-bold text-xs rounded-lg hover:bg-yellow-400 disabled:opacity-40 transition-all shadow-[0_0_10px_rgba(234,179,8,0.1)] hover:shadow-[0_0_15px_rgba(234,179,8,0.2)]"><Plus className="w-3.5 h-3.5"/></button>
                    </div>
                  </div>

                  {/* Team Registrations Section */}
                  <div>
                    <div className="flex items-center gap-2.5 mb-3">
                      <div className="p-1.5 bg-purple-500/10 border border-purple-500/20 rounded-lg">
                        <Users className="w-3.5 h-3.5 text-purple-400" />
                      </div>
                      <h5 className="text-[11px] font-bold text-zinc-300 uppercase tracking-widest">Team Registrations</h5>
                      <span className="text-[10px] text-zinc-600 bg-zinc-800/50 px-1.5 py-0.5 rounded">{event.registrations?.length ?? 0}</span>
                    </div>
                    {(!event.registrations || event.registrations.length === 0) ? (
                      <p className="text-zinc-600 text-xs italic">No teams registered yet.</p>
                    ) : (
                      <div className="space-y-1.5">
                        {event.registrations.map((r: EventRegistration) => (
                          <div key={r.id} className="flex items-center justify-between bg-zinc-900/40 border border-zinc-800/30 rounded-xl px-4 py-3 hover:border-zinc-700/40 transition-colors">
                            <div className="flex items-center gap-2 flex-wrap">
                              <span className="text-white font-medium text-sm">{r.teamName}</span>
                              {r.divisionName && <span className="text-zinc-500 text-[11px]">({r.divisionName})</span>}
                              <span className={cn('px-2 py-0.5 rounded-lg text-[9px] font-bold uppercase', r.status === 'APPROVED' ? 'bg-green-500/15 text-green-400 border border-green-500/20' : r.status === 'REJECTED' ? 'bg-red-500/15 text-red-400 border border-red-500/20' : 'bg-amber-500/15 text-amber-400 border border-amber-500/20')}>{r.status}</span>
                            </div>
                            {r.status === 'PENDING' && (
                              <div className="flex gap-1.5">
                                <button onClick={() => updateRegStatus(r.id, 'APPROVED', event.id)} className="p-1.5 bg-green-500/10 text-green-400 rounded-lg hover:bg-green-500/20 border border-green-500/15 transition-all"><Check className="w-3.5 h-3.5"/></button>
                                <button onClick={() => updateRegStatus(r.id, 'REJECTED', event.id)} className="p-1.5 bg-red-500/10 text-red-400 rounded-lg hover:bg-red-500/20 border border-red-500/15 transition-all"><X className="w-3.5 h-3.5"/></button>
                              </div>
                            )}
                          </div>
                        ))}
                      </div>
                    )}
                  </div>

                  {/* Player Registrations Section */}
                  <div>
                    <div className="flex items-center gap-2.5 mb-3">
                      <div className="p-1.5 bg-cyan-500/10 border border-cyan-500/20 rounded-lg">
                        <Users className="w-3.5 h-3.5 text-cyan-400" />
                      </div>
                      <h5 className="text-[11px] font-bold text-zinc-300 uppercase tracking-widest">Player Registrations</h5>
                      <span className="text-[10px] text-zinc-600 bg-zinc-800/50 px-1.5 py-0.5 rounded">{event.playerRegistrations?.length ?? 0}</span>
                    </div>
                    {(!event.playerRegistrations || event.playerRegistrations.length === 0) ? (
                      <p className="text-zinc-600 text-xs italic">No players registered yet.</p>
                    ) : (
                      <div className="space-y-1.5">
                        {event.playerRegistrations.map((r: EventRegistration) => (
                          <div key={r.id} className="flex items-center justify-between bg-zinc-900/40 border border-zinc-800/30 rounded-xl px-4 py-3 hover:border-zinc-700/40 transition-colors">
                            <div className="flex items-center gap-2 flex-wrap">
                              <span className="text-white font-medium text-sm">{r.userName}</span>
                              {r.packageName && <span className="text-zinc-500 text-[11px]">({r.packageName})</span>}
                              {r.divisionName && <span className="text-zinc-600 text-[11px]">· {r.divisionName}</span>}
                              <span className={cn('px-2 py-0.5 rounded-lg text-[9px] font-bold uppercase', r.status === 'APPROVED' ? 'bg-green-500/15 text-green-400 border border-green-500/20' : r.status === 'REJECTED' ? 'bg-red-500/15 text-red-400 border border-red-500/20' : 'bg-amber-500/15 text-amber-400 border border-amber-500/20')}>{r.status}</span>
                            </div>
                            {r.status === 'PENDING' && (
                              <div className="flex gap-1.5">
                                <button onClick={() => updatePlayerRegStatus(r.id, 'APPROVED', event.id)} className="p-1.5 bg-green-500/10 text-green-400 rounded-lg hover:bg-green-500/20 border border-green-500/15 transition-all"><Check className="w-3.5 h-3.5"/></button>
                                <button onClick={() => updatePlayerRegStatus(r.id, 'REJECTED', event.id)} className="p-1.5 bg-red-500/10 text-red-400 rounded-lg hover:bg-red-500/20 border border-red-500/15 transition-all"><X className="w-3.5 h-3.5"/></button>
                              </div>
                            )}
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </div>
                </motion.div>
              )}
              </AnimatePresence>
              </motion.div>
            );
          })}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
