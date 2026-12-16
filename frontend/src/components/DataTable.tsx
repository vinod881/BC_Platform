import { Box, Paper, Table, TableBody, TableCell, TableContainer, TableHead, TablePagination, TableRow } from '@mui/material';
import { ReactNode } from 'react';
import { Empty } from './ui';

export interface Column<T> {
  header: string;
  render: (row: T) => ReactNode;
  align?: 'left' | 'right' | 'center';
  hideOnMobile?: boolean;
}

export default function DataTable<T>({ columns, rows, rowKey, page, size, total, onPage, onSize, empty = 'Nothing to show.', onRowClick }: {
  columns: Column<T>[];
  rows: T[];
  rowKey: (row: T) => string | number;
  page?: number;
  size?: number;
  total?: number;
  onPage?: (p: number) => void;
  onSize?: (s: number) => void;
  empty?: string;
  onRowClick?: (row: T) => void;
}) {
  return (
    <Paper variant="outlined">
      <TableContainer>
        <Table size="small" stickyHeader>
          <TableHead>
            <TableRow>
              {columns.map((c) => (
                <TableCell key={c.header} align={c.align} sx={c.hideOnMobile ? { display: { xs: 'none', md: 'table-cell' } } : undefined}>{c.header}</TableCell>
              ))}
            </TableRow>
          </TableHead>
          <TableBody>
            {rows.map((r) => (
              <TableRow key={rowKey(r)} hover sx={onRowClick ? { cursor: 'pointer' } : undefined} onClick={onRowClick ? () => onRowClick(r) : undefined}>
                {columns.map((c) => (
                  <TableCell key={c.header} align={c.align} sx={c.hideOnMobile ? { display: { xs: 'none', md: 'table-cell' } } : undefined}>{c.render(r)}</TableCell>
                ))}
              </TableRow>
            ))}
          </TableBody>
        </Table>
        {rows.length === 0 && <Box><Empty text={empty} /></Box>}
      </TableContainer>
      {page !== undefined && size !== undefined && total !== undefined && onPage && (
        <TablePagination component="div" count={total} page={page} rowsPerPage={size} onPageChange={(_, p) => onPage(p)} onRowsPerPageChange={(e) => { onSize?.(Number(e.target.value)); onPage(0); }} rowsPerPageOptions={[10, 25, 50, 100]} />
      )}
    </Paper>
  );
}
