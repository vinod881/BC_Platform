import { useQuery } from '@tanstack/react-query';
import { Navigate, useParams } from 'react-router-dom';
import { api } from '../api/client';
import type { Collection } from '../api/types';
import { QueryState } from '../components/ui';

/** Old month links now open the group's monthly page on that month. */
export default function CollectionPage() {
  const cid = Number(useParams().id);
  const col = useQuery({ queryKey: ['collection', cid], queryFn: async () => (await api.get<Collection>(`/collections/${cid}`)).data });
  if (col.data) {
    return <Navigate to={`/groups/${col.data.groupId}?collection=${col.data.id}`} replace />;
  }
  return <QueryState isLoading={col.isLoading} error={col.error} refetch={() => void col.refetch()}>{null}</QueryState>;
}
