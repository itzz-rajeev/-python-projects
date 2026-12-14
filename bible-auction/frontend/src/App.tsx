import { Navigate, Route, Routes } from 'react-router-dom';
import { AccountPage } from './pages/AccountPage';
import { CreateRoomPage } from './pages/CreateRoomPage';
import { JoinRoomPage } from './pages/JoinRoomPage';
import { LandingPage } from './pages/LandingPage';
import { RoomPage } from './pages/RoomPage';
import { RulesPage } from './pages/RulesPage';

export function App() {
  return (
    <Routes>
      <Route path="/" element={<LandingPage />} />
      <Route path="/create" element={<CreateRoomPage />} />
      <Route path="/join" element={<JoinRoomPage />} />
      <Route path="/rules" element={<RulesPage />} />
      <Route path="/account" element={<AccountPage />} />
      <Route path="/room/:code" element={<RoomPage />} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
