import { createRoot } from 'react-dom/client'
import App from './App'
import { AttachmentPreviewProvider } from './AttachmentPreview'
import './homelense.css'
import './dashboard.css'
import './property.css'
import './details.css'
import './datePicker.css'

createRoot(document.getElementById('root')).render(<AttachmentPreviewProvider><App /></AttachmentPreviewProvider>)
