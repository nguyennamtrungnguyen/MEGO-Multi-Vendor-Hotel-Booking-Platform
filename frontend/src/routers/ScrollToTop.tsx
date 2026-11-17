import { useEffect } from "react";
import { useLocation } from "react-router-dom";
import { trackPageView } from "../services/trackingService";

const ScrollToTop = () => {
  const { pathname, search } = useLocation();

  useEffect(() => {
    window.scrollTo(0, 0);
  }, [pathname]);

  useEffect(() => {
    trackPageView(pathname + search);
  }, [pathname, search]);

  return null;
};

export default ScrollToTop;
