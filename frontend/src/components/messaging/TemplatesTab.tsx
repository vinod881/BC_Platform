import Delete from '@mui/icons-material/Delete';
import { Alert, Button, Chip, MenuItem, Stack, Tab, Tabs, TextField, Typography } from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useMemo, useRef, useState } from 'react';
import { deleteTemplate, getTemplates, saveTemplate } from '../../api/messaging';
import { ConfirmDialog, QueryState, useNotify } from '../ui';

const LANGUAGES: Record<string, string> = { EN: 'English', KN: 'Kannada', MR: 'Marathi' };
const SAMPLE: Record<string, string> = {
  MemberName: 'Ravi Kumar', BCName: 'Office BC', BCDate: '15 Dec 2026', WinnerName: 'Suresh', SeatNo: '7', Amount: '6500',
  FineAmount: '1000', TotalDue: '7500', DueDate: '25 Dec 2026', Month: 'December 2026', Organization: 'BC Office',
};

function preview(text: string): string {
  return text.replace(/\{([A-Za-z]+)}/g, (m, k: string) => SAMPLE[k] ?? m);
}

/** Edit the message texts. The English text is the fallback for any language without its own text. */
export default function TemplatesTab() {
  const qc = useQueryClient();
  const notify = useNotify();
  const q = useQuery({ queryKey: ['messaging', 'templates'], queryFn: getTemplates });
  const [code, setCode] = useState('BC_REMINDER');
  const [language, setLanguage] = useState('EN');
  const [subject, setSubject] = useState('');
  const [body, setBody] = useState('');
  const [newLang, setNewLang] = useState('');
  const [remove, setRemove] = useState(false);
  const bodyRef = useRef<HTMLTextAreaElement | null>(null);

  const forCode = useMemo(() => (q.data?.templates ?? []).filter((t) => t.code === code), [q.data, code]);
  const languages = useMemo(() => {
    const set = new Set(forCode.map((t) => t.language));
    if (newLang) set.add(newLang);
    return [...set].sort((a, b) => (a === 'EN' ? -1 : b === 'EN' ? 1 : a.localeCompare(b)));
  }, [forCode, newLang]);
  const current = forCode.find((t) => t.language === language);

  useEffect(() => {
    if (!languages.includes(language)) setLanguage('EN');
  }, [languages, language]);
  useEffect(() => {
    setSubject(current?.subject ?? '');
    setBody(current?.body ?? '');
  }, [current, code, language]);

  const save = useMutation({
    mutationFn: () => saveTemplate({ code, language, subject, body }),
    onSuccess: () => { notify.success('Template saved.'); setNewLang(''); void qc.invalidateQueries({ queryKey: ['messaging', 'templates'] }); },
    onError: notify.error,
  });
  const del = useMutation({
    mutationFn: () => deleteTemplate(code, language),
    onSuccess: () => { notify.success('Template deleted.'); setRemove(false); setLanguage('EN'); void qc.invalidateQueries({ queryKey: ['messaging', 'templates'] }); },
    onError: (e) => { setRemove(false); notify.error(e); },
  });

  const insert = (name: string) => {
    const el = bodyRef.current;
    const token = `{${name}}`;
    if (!el) { setBody(body + token); return; }
    const start = el.selectionStart ?? body.length;
    const end = el.selectionEnd ?? body.length;
    setBody(body.slice(0, start) + token + body.slice(end));
    requestAnimationFrame(() => { el.focus(); el.setSelectionRange(start + token.length, start + token.length); });
  };

  const addable = Object.keys(LANGUAGES).filter((l) => !languages.includes(l));

  return (
    <QueryState isLoading={q.isLoading} error={q.error} refetch={() => void q.refetch()}>
      <Stack spacing={2}>
        <Alert severity="info">Messages are built from these texts. Use the placeholders below; each member gets the text in their own language, or English when that language has no text yet.</Alert>
        <TextField select label="Message" value={code} onChange={(e) => { setCode(e.target.value); setLanguage('EN'); setNewLang(''); }} sx={{ maxWidth: 420 }}>
          {Object.entries(q.data?.codes ?? {}).map(([c, d]) => <MenuItem key={c} value={c}>{d}</MenuItem>)}
        </TextField>
        <Stack direction="row" alignItems="center" spacing={1} flexWrap="wrap" useFlexGap>
          <Tabs value={language} onChange={(_, v: string) => setLanguage(v)} variant="scrollable" sx={{ minHeight: 40 }}>
            {languages.map((l) => <Tab key={l} value={l} label={LANGUAGES[l] ?? l} sx={{ minHeight: 40 }} />)}
          </Tabs>
          {addable.length > 0 && (
            <TextField select size="small" label="Add language" value="" onChange={(e) => { setNewLang(e.target.value); setLanguage(e.target.value); }} sx={{ minWidth: 150 }}>
              {addable.map((l) => <MenuItem key={l} value={l}>{LANGUAGES[l]}</MenuItem>)}
            </TextField>
          )}
        </Stack>
        {!current && <Alert severity="warning">There is no {LANGUAGES[language] ?? language} text yet. Write it below and save; until then English is used.</Alert>}
        <TextField label="Subject (used for e-mail)" value={subject} onChange={(e) => setSubject(e.target.value)} slotProps={{ htmlInput: { maxLength: 200 } }} />
        <TextField label="Message" value={body} onChange={(e) => setBody(e.target.value)} multiline minRows={8} inputRef={bodyRef} slotProps={{ htmlInput: { maxLength: 4000 } }} />
        <Stack direction="row" spacing={0.5} flexWrap="wrap" useFlexGap alignItems="center">
          <Typography variant="caption" color="text.secondary" sx={{ mr: 1 }}>Insert:</Typography>
          {(q.data?.placeholders ?? []).map((p) => <Chip key={p} size="small" label={`{${p}}`} onClick={() => insert(p)} />)}
        </Stack>
        <Stack direction="row" spacing={1}>
          <Button variant="contained" onClick={() => save.mutate()} disabled={save.isPending || !subject.trim() || !body.trim()}>Save template</Button>
          {current && language !== 'EN' && <Button color="error" startIcon={<Delete />} onClick={() => setRemove(true)}>Delete this language</Button>}
        </Stack>
        <Typography variant="subtitle2">Preview (sample values)</Typography>
        <Alert severity="success" icon={false} sx={{ whiteSpace: 'pre-wrap' }}>
          <b>{preview(subject)}</b>{'\n\n'}{preview(body)}
        </Alert>
      </Stack>
      <ConfirmDialog open={remove} danger title="Delete template" confirmLabel="Delete" busy={del.isPending} onClose={() => setRemove(false)} onConfirm={() => del.mutate()}
        message="Members who use this language will receive the English text instead." />
    </QueryState>
  );
}
