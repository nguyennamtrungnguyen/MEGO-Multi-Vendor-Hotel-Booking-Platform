import { useState, useMemo, useEffect } from "react";
import { useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { X } from "../../../components/common/Icons";
import {
  HotelFilters,
  HotelFiltersDrawer,
  HotelSortBar,
  HotelList,
  HotelPagination,
  HotelAiVectorSearchBar,
} from "../components/listhotel";
import { HotelsService } from "../../../services/hotels.service";
import { trackSearchHotel } from "../../../services/trackingService";
import type {
  HotelFilterState,
  HotelItem,
  HotelSearchParams,
  PaginatedResult,
  PropertyType,
  SortCriteria,
} from "../../../types/accommodation";

export const HotelsPage = () => {
  const { t } = useTranslation();
  const [searchParams, setSearchParams] = useSearchParams();
  const [isMobileFiltersOpen, setIsMobileFiltersOpen] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [loadError, setLoadError] = useState("");

  // AI Vector Search states
  const initialAiQuery = searchParams.get("aiQuery") || "";
  const [aiQuery, setAiQuery] = useState(initialAiQuery);
  const [isAiLoading, setIsAiLoading] = useState(false);
  const [isAiSearchActive, setIsAiSearchActive] = useState(Boolean(initialAiQuery));

  useEffect(() => {
    document.title = "Danh sách khách sạn & khu nghỉ dưỡng | MeGo";
  }, []);

  useEffect(() => {
    const q = searchParams.get("destination") || searchParams.get("keyword") || searchParams.get("aiQuery") || "";
    trackSearchHotel({
      keyword: q,
      checkIn: searchParams.get("checkIn") || "",
      checkOut: searchParams.get("checkOut") || "",
      guests: searchParams.get("guests") || "2",
    });
  }, [searchParams]);

  // 1. Extract Search Parameters from URL
  const destination = searchParams.get("destination") || searchParams.get("keyword") || "";
  const keyword = searchParams.get("keyword") || "";
  const checkIn = searchParams.get("checkIn") || "";
  const checkOut = searchParams.get("checkOut") || "";
  const guests = searchParams.get("guests")
    ? parseInt(searchParams.get("guests")!, 10)
    : 2;
  const rooms = searchParams.get("rooms")
    ? parseInt(searchParams.get("rooms")!, 10)
    : 1;
  const sort = (searchParams.get("sort") as SortCriteria) || "recommended";
  const page = searchParams.get("page")
    ? parseInt(searchParams.get("page")!, 10)
    : 1;
  const viewMode = (searchParams.get("view") as "list" | "map") || "list";

  // 2. Extract Filters from URL
  const filters: HotelFilterState = useMemo(() => {
    const starsParam = searchParams.get("stars");
    const stars = starsParam
      ? starsParam
          .split(",")
          .map((s) => parseInt(s, 10))
          .filter(Boolean)
      : [];

    const typesParam = searchParams.get("types");
    const propertyTypes = typesParam
      ? (typesParam.split(",") as PropertyType[])
      : [];

    const amenitiesParam = searchParams.get("amenities");
    const amenities = amenitiesParam ? amenitiesParam.split(",") : [];

    const policiesParam = searchParams.get("policies");
    const policies = policiesParam ? policiesParam.split(",") : [];
    const priceRange = searchParams.get("priceRange") || undefined;
    const minPriceParam = searchParams.get("minPrice");
    const maxPriceParam = searchParams.get("maxPrice");
    const minPrice = minPriceParam ? parseFloat(minPriceParam) : undefined;
    const maxPrice = maxPriceParam ? parseFloat(maxPriceParam) : undefined;
    const ratingThreshold = searchParams.get("rating")
      ? parseFloat(searchParams.get("rating")!)
      : undefined;

    return {
      minPrice: Number.isFinite(minPrice) ? minPrice : undefined,
      maxPrice: Number.isFinite(maxPrice) ? maxPrice : undefined,
      priceRange,
      stars,
      ratingThreshold,
      amenities,
      propertyTypes,
      policies,
    };
  }, [searchParams]);

  // 3. Count active filters
  const activeFilterCount = useMemo(() => {
    let count = 0;
    const hasPriceFilter =
      Boolean(filters.priceRange) ||
      typeof filters.minPrice === "number" ||
      typeof filters.maxPrice === "number";
    if (hasPriceFilter) count += 1;
    count += filters.stars.length;
    if (filters.ratingThreshold) count += 1;
    count += filters.propertyTypes.length;
    count += filters.amenities.length;
    count += filters.policies.length;
    return count;
  }, [filters]);

  // 4. Query Hotels via HotelsService
  const searchParamsObject: HotelSearchParams = useMemo(
    () => ({
      destination,
      keyword,
      checkIn,
      checkOut,
      guests,
      rooms,
      sort,
      page,
      limit: 6,
      view: viewMode,
    }),
    [destination, keyword, checkIn, checkOut, guests, rooms, sort, page, viewMode]
  );

  const [searchResult, setSearchResult] = useState<PaginatedResult<HotelItem>>({
    items: [],
    total: 0,
    page: 1,
    totalPages: 0,
    limit: 6,
  });

  // Helper
  const updateUrlParams = (updater: (p: URLSearchParams) => void) => {
    const next = new URLSearchParams(searchParams);
    updater(next);
    setSearchParams(next, { replace: true });
  };

  // Trigger AI Vector Search
  const handleAiSearch = async (queryText: string) => {
    setIsAiLoading(true);
    setIsAiSearchActive(true);
    setAiQuery(queryText);
    updateUrlParams((p) => {
      p.set("aiQuery", queryText);
      p.set("page", "1");
    });

    try {
      const vectorResults = await HotelsService.searchByVector(queryText, 15);
      setLoadError("");
      if (vectorResults && vectorResults.length > 0) {
        setSearchResult({
          items: vectorResults,
          total: vectorResults.length,
          page: 1,
          limit: 15,
          totalPages: 1,
        });
      } else {
        // Nếu không có kết quả vector, vẫn giữ danh sách trống có thông báo
        setSearchResult({
          items: [],
          total: 0,
          page: 1,
          limit: 15,
          totalPages: 1,
        });
      }
    } catch (err) {
      console.error("[HotelsPage] AI Search error:", err);
      setSearchResult({
        items: [],
        total: 0,
        page: 1,
        limit: 15,
        totalPages: 0,
      });
      setLoadError("Không thể tìm kiếm khách sạn. Vui lòng thử lại.");
    } finally {
      setIsAiLoading(false);
    }
  };

  const handleClearAiSearch = () => {
    setIsAiSearchActive(false);
    setAiQuery("");
    updateUrlParams((p) => p.delete("aiQuery"));
    setIsLoading(true);
    setLoadError("");
    HotelsService.fetchHotels(searchParamsObject, filters)
      .then((res) => setSearchResult(res))
      .catch((err) => {
        console.error("[HotelsPage] Fetch hotels error:", err);
        setSearchResult({
          items: [],
          total: 0,
          page: 1,
          totalPages: 0,
          limit: 6,
        });
        setLoadError("Không thể tải danh sách khách sạn. Vui lòng thử lại.");
      })
      .finally(() => setIsLoading(false));
  };

  useEffect(() => {
    let isMounted = true;

    // Nếu đang trong chế độ tìm kiếm AI bằng URL param ban đầu
    if (initialAiQuery && isAiSearchActive) {
      handleAiSearch(initialAiQuery);
      return;
    }

    if (!isAiSearchActive) {
      setIsLoading(true);
      setLoadError("");
      HotelsService.fetchHotels(searchParamsObject, filters)
        .then((res) => {
          if (isMounted) {
            setSearchResult(res);
            setLoadError("");
          }
        })
        .catch((err) => {
          console.error("[HotelsPage] Fetch hotels error:", err);
          if (isMounted) {
            setSearchResult({
              items: [],
              total: 0,
              page: 1,
              totalPages: 0,
              limit: 6,
            });
            setLoadError(t("hotels.loadError"));
          }
        })
        .finally(() => {
          if (isMounted) setIsLoading(false);
        });
    }

    return () => {
      isMounted = false;
    };
  }, [searchParamsObject, filters, isAiSearchActive]);

  const handleFiltersChange = (next: HotelFilterState) => {
    setIsLoading(true);
    updateUrlParams((p) => {
      p.set("page", "1");

      const hasExplicitPriceRange =
        typeof next.minPrice === "number" ||
        typeof next.maxPrice === "number";

      if (hasExplicitPriceRange) {
        if (typeof next.minPrice === "number") {
          p.set("minPrice", next.minPrice.toString());
        } else {
          p.delete("minPrice");
        }

        if (typeof next.maxPrice === "number") {
          p.set("maxPrice", next.maxPrice.toString());
        } else {
          p.delete("maxPrice");
        }

        p.delete("priceRange");
      } else if (next.priceRange) {
        p.set("priceRange", next.priceRange);
        p.delete("minPrice");
        p.delete("maxPrice");
      } else {
        p.delete("priceRange");
        p.delete("minPrice");
        p.delete("maxPrice");
      }

      if (next.stars.length > 0) {
        p.set("stars", next.stars.join(","));
      } else {
        p.delete("stars");
      }

      if (next.ratingThreshold) {
        p.set("rating", next.ratingThreshold.toString());
      } else {
        p.delete("rating");
      }

      if (next.propertyTypes.length > 0) {
        p.set("types", next.propertyTypes.join(","));
      } else {
        p.delete("types");
      }

      if (next.amenities.length > 0) {
        p.set("amenities", next.amenities.join(","));
      } else {
        p.delete("amenities");
      }

      if (next.policies.length > 0) {
        p.set("policies", next.policies.join(","));
      } else {
        p.delete("policies");
      }
    });
    setTimeout(() => setIsLoading(false), 200);
  };

  const handleResetFilters = () => {
    setIsLoading(true);
    updateUrlParams((p) => {
      p.delete("priceRange");
      p.delete("minPrice");
      p.delete("maxPrice");
      p.delete("stars");
      p.delete("rating");
      p.delete("types");
      p.delete("amenities");
      p.delete("policies");
      p.set("page", "1");
    });
    setTimeout(() => setIsLoading(false), 200);
  };

  const handleSortChange = (s: SortCriteria) =>
    updateUrlParams((p) => {
      p.set("sort", s);
      p.set("page", "1");
    });

  const handleViewModeChange = (mode: "list" | "map") =>
    updateUrlParams((p) =>
      mode === "map" ? p.set("view", "map") : p.delete("view")
    );

  const handlePageChange = (newPage: number) => {
    updateUrlParams((p) => p.set("page", newPage.toString()));
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  return (
    <div
      className="min-h-screen font-sans pb-16 transition-colors duration-200"
      style={{ backgroundColor: "var(--bg-page)", color: "var(--text-primary)" }}
    >
      {/* ── Main Two-Column Container (Max 1440px, centered) ── */}
      <main className="max-w-[1440px] mx-auto px-4 sm:px-6 lg:px-8 pt-6">
        <div className="flex flex-col lg:flex-row items-start gap-6">
          {/* ── 1. LEFT SIDEBAR: Filters (~270px) ─────────────────────────── */}
          <aside className="hidden lg:block w-[270px] shrink-0 sticky top-[84px] max-h-[calc(100vh-100px)] overflow-y-auto">
            <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-4">
              <HotelFilters
                filters={filters}
                onChange={handleFiltersChange}
                onReset={handleResetFilters}
                totalActiveCount={activeFilterCount}
              />
            </div>
          </aside>

          {/* ── 2. RIGHT CONTENT: Sort Toolbar + Active Tags + Hotel Cards + Pagination ── */}
          <section className="flex-1 min-w-0 w-full space-y-3.5">
            {/* AI Vector Search Bar */}
            <HotelAiVectorSearchBar
              onSearch={handleAiSearch}
              onClear={handleClearAiSearch}
              isLoading={isAiLoading}
              activeQuery={aiQuery}
            />

            {/* AI Search Active Banner */}
            {isAiSearchActive && (
              <div className="flex items-center justify-between gap-3 px-4 py-3 rounded-2xl bg-gradient-to-r from-blue-50 to-indigo-50 border border-blue-100/90 shadow-xs">
                <div className="flex items-center gap-2.5 text-xs sm:text-sm text-slate-900 font-medium">
                  <img
                    src="/assets/mego-ai.png"
                    onError={(e) => {
                      e.currentTarget.src = "/mego-ai.png";
                    }}
                    alt="MeGo AI"
                    className="w-5 h-5 rounded-full object-cover shrink-0 ring-1 ring-blue-400"
                  />
                  <span>
                    {t("hotels.aiBannerPrefix")} <strong>MeGo AI</strong> {t("hotels.aiBannerFor")}{" "}
                    <strong className="text-[#1677FF]">"{aiQuery}"</strong> — {t("hotels.aiBannerFound")}{" "}
                    <strong>{searchResult.total}</strong> {t("hotels.aiBannerSuffix")}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={handleClearAiSearch}
                  className="text-xs font-semibold text-[#1677FF] hover:text-blue-800 underline shrink-0 cursor-pointer"
                >
                  {t("hotels.viewAllHotels")}
                </button>
              </div>
            )}

            {/* Top Toolbar: Title, Subtitle, Sort, View Toggle */}
            <HotelSortBar
              total={searchResult.total}
              destination={isAiSearchActive ? t("hotels.aiPrefix", { query: aiQuery }) : destination}
              hasSearched={Boolean(destination.trim() || isAiSearchActive || activeFilterCount > 0)}
              currentSort={sort}
              onSortChange={handleSortChange}
              viewMode={viewMode}
              onViewModeChange={handleViewModeChange}
              onOpenMobileFilters={() => setIsMobileFiltersOpen(true)}
              activeFilterCount={activeFilterCount}
            />

            {/* Active Filters Summary Chips */}
            {activeFilterCount > 0 && !isAiSearchActive && (
              <div className="flex flex-wrap items-center gap-2 bg-white p-3 rounded-2xl border border-slate-200/90 shadow-xs">
                <span className="text-xs text-slate-500 font-semibold mr-1">
                  {t("hotels.filteringBy")}
                </span>

                {(filters.priceRange ||
                  typeof filters.minPrice === "number" ||
                  typeof filters.maxPrice === "number") && (
                  <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-blue-50 text-blue-700 text-xs font-medium">
                    {t("hotels.priceChip", { range: filters.priceRange || `${filters.minPrice ?? 0} - ${filters.maxPrice ?? 0}` })}
                    <button
                      type="button"
                      onClick={() =>
                        handleFiltersChange({
                          ...filters,
                          priceRange: undefined,
                          minPrice: undefined,
                          maxPrice: undefined,
                        })
                      }
                      className="hover:text-red-500"
                    >
                      <X className="w-3 h-3" />
                    </button>
                  </span>
                )}

                {filters.stars.map((star) => (
                  <span
                    key={star}
                    className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-blue-50 text-blue-700 text-xs font-medium"
                  >
                    {t("hotels.starChip", { star })}
                    <button
                      type="button"
                      onClick={() =>
                        handleFiltersChange({
                          ...filters,
                          stars: filters.stars.filter((s) => s !== star),
                        })
                      }
                      className="hover:text-red-500"
                    >
                      <X className="w-3 h-3" />
                    </button>
                  </span>
                ))}

                {filters.propertyTypes.map((type) => (
                  <span
                    key={type}
                    className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-blue-50 text-blue-700 text-xs font-medium"
                  >
                    {t("hotels.typeChip", { type })}
                    <button
                      type="button"
                      onClick={() =>
                        handleFiltersChange({
                          ...filters,
                          propertyTypes: filters.propertyTypes.filter(
                            (t) => t !== type
                          ),
                        })
                      }
                      className="hover:text-red-500"
                    >
                      <X className="w-3 h-3" />
                    </button>
                  </span>
                ))}

                {filters.amenities.map((amenity) => (
                  <span
                    key={amenity}
                    className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-blue-50 text-blue-700 text-xs font-medium"
                  >
                    {amenity}
                    <button
                      type="button"
                      onClick={() =>
                        handleFiltersChange({
                          ...filters,
                          amenities: filters.amenities.filter(
                            (a) => a !== amenity
                          ),
                        })
                      }
                      className="hover:text-red-500"
                    >
                      <X className="w-3 h-3" />
                    </button>
                  </span>
                ))}

                <button
                  type="button"
                  onClick={handleResetFilters}
                  className="text-xs text-red-500 hover:text-red-600 font-semibold underline ml-auto pl-2"
                >
                  {t("hotels.clearAll")}
                </button>
              </div>
            )}

            {/* List / Map of Hotels */}
            {loadError && (
              <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-700">
                {loadError}
              </p>
            )}
            <HotelList
              hotels={searchResult.items}
              isLoading={isLoading || isAiLoading}
              onResetFilters={handleResetFilters}
              viewMode={viewMode}
            />

            {/* Pagination */}
            {viewMode === "list" && searchResult.totalPages > 1 && (
              <HotelPagination
                currentPage={searchResult.page}
                totalPages={searchResult.totalPages}
                totalItems={searchResult.total}
                limit={searchResult.limit}
                onPageChange={handlePageChange}
              />
            )}
          </section>
        </div>
      </main>

      {/* Mobile/Tablet Filter Drawer */}
      <HotelFiltersDrawer
        isOpen={isMobileFiltersOpen}
        onClose={() => setIsMobileFiltersOpen(false)}
        filters={filters}
        onFiltersChange={handleFiltersChange}
        onReset={handleResetFilters}
        totalCount={searchResult.total}
      />
    </div>
  );
};

export default HotelsPage;
