import { useQueryClient } from '@tanstack/react-query';
import { useCallback } from 'react';

/** Refreshes every screen that shows payments, months, winners or dashboard totals after any change. */
export function useBcRefresh(groupId?: number) {
  const qc = useQueryClient();
  return useCallback(() => {
    for (const key of ['collection', 'collections', 'payments', 'winners', 'dashboard', 'pending', 'exports', 'groups', 'group', 'receipts', 'office']) {
      void qc.invalidateQueries({ queryKey: [key] });
    }
    if (groupId !== undefined) {
      void qc.invalidateQueries({ queryKey: ['group', groupId] });
    }
  }, [qc, groupId]);
}
