import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { HashRouter } from 'react-router'
import { Toaster } from 'sonner'
import './index.css'
import { App } from '@/app'
import { TooltipProvider } from '@/components/ui/tooltip'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <TooltipProvider delayDuration={300}>
      <HashRouter><App /></HashRouter>
      <Toaster position="bottom-right" toastOptions={{ classNames: { toast: '!bg-popover !text-popover-foreground !border-border !font-sans !text-sm' } }} />
    </TooltipProvider>
  </StrictMode>,
)
