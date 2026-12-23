import { BrowserRouter } from 'react-router-dom'
import { QueryClientProvider } from '@tanstack/react-query'
import { App as AntApp, ConfigProvider } from 'antd'
import frFR from 'antd/locale/fr_FR'
import { AuthProvider } from './contexts/AuthContext'
import AppRoutes from './routes/AppRoutes'
import { queryClient } from './lib/queryClient'

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <ConfigProvider
        locale={frFR}
        theme={{
          token: {
            colorPrimary: '#003a8c',
            colorLink: '#003a8c',
            borderRadius: 8,
            fontFamily: "-apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif",
            boxShadow: '0 2px 8px rgba(0,21,41,0.08)',
            boxShadowSecondary: '0 6px 20px rgba(0,21,41,0.12)',
          },
          components: {
            Card: {
              boxShadow: '0 1px 6px rgba(0,21,41,0.07)',
              headerBg: 'transparent',
            },
            Table: {
              headerBg: '#f8faff',
              headerColor: '#001529',
              rowHoverBg: '#f0f5ff',
              borderColor: '#e8ecf4',
            },
            Menu: {
              darkItemSelectedBg: 'rgba(250,173,20,0.12)',
              darkSubMenuItemBg: '#000c17',
              itemBorderRadius: 6,
            },
            Button: {
              primaryShadow: '0 4px 12px rgba(0,58,140,0.3)',
            },
            Statistic: {
              titleFontSize: 13,
            },
            Badge: {
              colorBgContainer: '#fff',
            },
          },
        }}
      >
        <AntApp>
          <AuthProvider>
            <BrowserRouter>
              <AppRoutes />
            </BrowserRouter>
          </AuthProvider>
        </AntApp>
      </ConfigProvider>
    </QueryClientProvider>
  )
}
