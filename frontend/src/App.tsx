
import { ToastContainer } from "react-toastify";
import "react-toastify/dist/ReactToastify.css";
import AppRoutes from "./routers/AppRoutes";
import ChatWidget from "./components/chat/ChatWidget";

function App() {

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

      {/* Main Application Routing with Header */}
      <AppRoutes />

      {/* Shared support assistant, mounted once outside the route tree. */}
      <ChatWidget />
    </>
  );
}

export default App;
