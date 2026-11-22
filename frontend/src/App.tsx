
import { ToastContainer } from "react-toastify";
import "react-toastify/dist/ReactToastify.css";
import AppRoutes from "./routers/AppRoutes";
import ChatWidget from "./components/chat/ChatWidget";
import FestivalOverlay from "./components/festival/FestivalOverlay";
import FestivalNoticeBar from "./components/festival/FestivalNoticeBar";
import FestivalBanner from "./components/festival/FestivalBanner";
import { useTheme } from "./contexts/ThemeContext";

function AppContent() {
  const { isFestival } = useTheme();

  return (
    <>
      {/* Toast Notification Container */}
      <ToastContainer
        position="top-right"
        autoClose={3000}
        hideProgressBar={false}
        closeOnClick
        pauseOnHover
      />

      {/* ── Festival Layer ── */}
      {isFestival && (
        <>
          {/* Top notice bar */}
          <FestivalNoticeBar />
          {/* Hanging lights decoration */}
          <FestivalBanner />
          {/* Canvas fireworks + snow */}
          <FestivalOverlay />
        </>
      )}

      {/* Main Application Routing with Header */}
      <AppRoutes />

      {/* Shared support assistant, mounted once outside the route tree. */}
      <ChatWidget />
    </>
  );
}

function App() {
  return <AppContent />;
}

export default App;
