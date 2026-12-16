import { CssBaseline, PaletteMode, ThemeProvider, createTheme } from '@mui/material';
import { createContext, ReactNode, useContext, useMemo, useState } from 'react';

interface ColorMode {
  mode: PaletteMode;
  toggle: () => void;
}

const Ctx = createContext<ColorMode>({ mode: 'light', toggle: () => undefined });

export function useColorMode() {
  return useContext(Ctx);
}

function initialMode(): PaletteMode {
  try {
    const saved = localStorage.getItem('bc-color-mode');
    if (saved === 'dark' || saved === 'light') {
      return saved;
    }
  } catch {
    // storage may be unavailable
  }
  return window.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

export function AppThemeProvider({ children }: { children: ReactNode }) {
  const [mode, setMode] = useState<PaletteMode>(initialMode);
  const value = useMemo<ColorMode>(
    () => ({
      mode,
      toggle: () =>
        setMode((m) => {
          const next = m === 'light' ? 'dark' : 'light';
          try {
            localStorage.setItem('bc-color-mode', next);
          } catch {
            // ignore
          }
          return next;
        }),
    }),
    [mode],
  );
  const theme = useMemo(
    () =>
      createTheme({
        palette: {
          mode,
          primary: { main: mode === 'light' ? '#1e3a8a' : '#8fb0ff' },
          secondary: { main: '#0d9488' },
          background: mode === 'light' ? { default: '#f3f5fa', paper: '#ffffff' } : { default: '#0b1020', paper: '#141a2e' },
        },
        shape: { borderRadius: 12 },
        typography: {
          fontFamily: '"Inter","Segoe UI",Roboto,"Helvetica Neue",Arial,sans-serif',
          h4: { fontWeight: 700 },
          h5: { fontWeight: 700 },
          h6: { fontWeight: 600 },
          button: { textTransform: 'none', fontWeight: 600 },
        },
        components: {
          MuiCssBaseline: {
            styleOverrides: {
              body: {
                backgroundAttachment: 'fixed',
                backgroundImage: mode === 'light'
                  ? 'linear-gradient(180deg, #dbe6ff 0px, #eef2fb 340px, #f3f5fa 100%)'
                  : 'linear-gradient(180deg, #16204a 0px, #0b1020 340px)',
              },
            },
          },
          MuiPaper: { styleOverrides: { root: { backgroundImage: 'none' } } },
          MuiCard: {
            defaultProps: { variant: 'outlined' },
            styleOverrides: {
              root: {
                borderRadius: 16,
                borderColor: mode === 'light' ? 'rgba(30,58,138,0.10)' : 'rgba(255,255,255,0.10)',
                boxShadow: mode === 'light' ? '0 4px 16px rgba(30,58,138,0.08)' : '0 4px 16px rgba(0,0,0,0.35)',
              },
            },
          },
          MuiButton: { defaultProps: { disableElevation: true } },
          MuiTableCell: { styleOverrides: { head: { fontWeight: 700, whiteSpace: 'nowrap' } } },
        },
      }),
    [mode],
  );
  return (
    <Ctx.Provider value={value}>
      <ThemeProvider theme={theme}>
        <CssBaseline />
        {children}
      </ThemeProvider>
    </Ctx.Provider>
  );
}
