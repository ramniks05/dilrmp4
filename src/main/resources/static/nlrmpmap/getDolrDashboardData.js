// Coupler.io-inspired color palette
var COUPLER_COLORS = [
    '#4c6ef5', '#5c7cfa', '#12b886', '#7950f2',
    '#fd7e14', '#15aabf', '#e64980', '#40c057'
];

var COUPLER_CHART_THEME = {
    chart: {
        backgroundColor: 'transparent',
        style: { fontFamily: 'Inter, sans-serif' }
    },
    title: { style: { fontSize: '14px', fontWeight: '600', color: '#374151' } },
    credits: { enabled: false },
    legend: { itemStyle: { fontSize: '12px', color: '#6b7280', fontWeight: '500' } },
    tooltip: {
        backgroundColor: '#ffffff',
        borderColor: '#e8ecf1',
        borderRadius: 8,
        shadow: true,
        style: { fontSize: '13px' }
    }
};

function formatPercent(value) {
    var n = Number(value);
    return isFinite(n) ? n.toFixed(1) + '%' : 'N/A';
}

function formatIndianNumber(num) {
    if (num === null || num === undefined) return '0';
    const numParts = num.toString().split('.');
    let integerPart = numParts[0];
    const decimalPart = numParts.length > 1 ? '.' + numParts[1] : '';
    integerPart = integerPart.replace(/(\d)(?=(\d\d)+\d$)/g, "$1,");
    return integerPart + decimalPart;
}

function showLoader() {
    $("#wait").addClass("active");
}

function hideLoader() {
    $("#wait").removeClass("active");
}

function loadNewComponentStats() {
    if (!document.getElementById('legacyTotalDigitisedPages')) {
        return;
    }
    var counts = ['legacyTotalDigitisedPages', 'legacyTotalPages', 'revenueTotalDigitisedPages', 'revenueTotalPages',
        'srosModernisedTotal', 'srosUsingOnlineRegistration'];
    var percents = ['legacyTotalDigitisedPercent', 'revenueTotalDigitisedPercent', 'srosModernisedTotalPercent'];
    $.ajax({ url: '/site/home-preview/component-totals', method: 'GET' })
        .done(function (totals) {
            counts.forEach(function (key) {
                var n = Number(totals[key]);
                $('#' + key).text(isFinite(n) ? Math.round(n).toLocaleString('en-IN') : '-');
            });
            percents.forEach(function (key) {
                var p = Number(totals[key]);
                $('#' + key).text(isFinite(p) ? p.toFixed(1) + '%' : '-');
            });
        })
        .fail(function () {
            counts.concat(percents).forEach(function (key) { $('#' + key).text('-'); });
        });
}

$(document).ready(function () {
    loadNewComponentStats();
    $.ajax({
        url: '/getDolrDashboardData',
        method: 'GET',
        beforeSend: showLoader,
        success: function (data) {
            hideLoader();

            $('#totalDistrict').text(formatIndianNumber(data.totalDistrict || '0'));
            $('#totalTehsil').text(formatIndianNumber(data.totalTehsil || '0'));
            $('#totalVillage').text(formatIndianNumber(data.totalVillage || '0'));
            $('#villagesComputerizationCompleted').text(formatIndianNumber(data.villagesComputerizationCompleted || '0'));
            $('#totalDigitizedMapsFmbTippans').text(formatIndianNumber(data.totalDigitizedMapsFmbTippans || '0'));
            $('#mrrCompleted').text(formatIndianNumber(data.mrrCompleted || '0'));
            $('#villagesFinalPromulgationDone').text(formatIndianNumber(data.villagesFinalPromulgationDone || '0'));
            $('#revenueCourtsComputerized').text(formatIndianNumber(data.revenueCourtsComputerized || '0'));
            $('#villagesWith100PercentRorLinkedAadhaar').text(formatIndianNumber(data.villagesWith100PercentRorLinkedAadhaar || '0'));
            $('#totalSro').text(formatIndianNumber(data.totalSro || '0'));
            $('#sroComputerized').text(formatIndianNumber(data.sroComputerized || '0'));
            $('#villagesWithUlipn').text(formatIndianNumber(data.villagesWithUlipn || '0'));
            $('#villagesComputerizationCompletedPercent').text(formatPercent(data.villagesComputerizationCompletedPercent));
            $('#digitizedMapsFmbTippansPercent').text(formatPercent(data.digitizedMapsFmbTippansPercent));
            $('#mrrCompletedPercent').text(formatPercent(data.mrrCompletedOutOfTotalSanctionedPercentforDashboaerd));
            $('#surveyCompletedVillagePercent').text(formatPercent(data.surveyCompletedVillagePercent));
            $('#totalRevenueCourtsPercent').text(formatPercent(data.totalRevenueCourtsPercent));
            $('#villagesWith100PercentRorLinkedAadhaarPercent').text(formatPercent(data.villagesWith100PercentRorLinkedAadhaarPercent));
            $('#sroComputerizedPercent').text(formatPercent(data.sroComputerizedPercent));
            $('#villagesWithUlipnPercent').text(formatPercent(data.villagesWithUlipnPercent));
            if (typeof fetchStateData === 'function') {
                fetchStateData();
            }

            var totalDistrict = data.totalDistrict || 0;
            var totalTehsil = data.totalTehsil || 0;
            var totalVillage = data.totalVillage || 0;
            var totalState = 36;

            var stateChartData = [
                { name: 'Districts', value: totalDistrict },
                { name: 'Tehsils', value: totalTehsil },
                { name: 'Villages', value: totalVillage },
                { name: 'States/UTs', value: totalState }
            ];

            var geoColors = ['#4c6ef5', '#12b886', '#7950f2', '#fd7e14'];

            Highcharts.chart('containerState', Highcharts.merge(COUPLER_CHART_THEME, {
                chart: { type: 'pie' },
                title: { text: null },
                tooltip: {
                    pointFormat: '<b>{point.name}:</b> {point.formattedValue}'
                },
                plotOptions: {
                    pie: {
                        innerSize: '55%',
                        borderWidth: 0,
                        dataLabels: {
                            enabled: true,
                            format: '{point.label}',
                            style: { fontSize: '12px', fontWeight: '600', color: '#374151' }
                        },
                        showInLegend: true
                    }
                },
                series: [{
                    name: 'Master Details',
                    data: stateChartData.map(function (item, index) {
                        return {
                            name: item.name,
                            y: item.value,
                            formattedValue: formatIndianNumber(item.value),
                            label: formatIndianNumber(item.value),
                            color: geoColors[index]
                        };
                    })
                }]
            }));

            let villagesGeoreferenced = data.villagesFinalPromulgationDone || 0;
            let villagesWithUlipn = data.villagesWithUlipn || 0;
            let villages = data.totalVillage || 0;

            let chartData = [
                { name: 'Survey / Re-survey Completed (Villages)', y: villagesGeoreferenced, color: '#4c6ef5' },
                { name: 'ULPIN Villages', y: villagesWithUlipn, color: '#12b886' }
            ];

            Highcharts.chart('villagesDonutChart', Highcharts.merge(COUPLER_CHART_THEME, {
                chart: {
                    type: 'pie',
                    events: {
                        render: function () {
                            let chart = this;
                            if (chart.customLabel) {
                                chart.customLabel.destroy();
                            }
                            chart.customLabel = chart.renderer.text(
                                'Total Villages<br><span style="font-size:18px;font-weight:700">' + formatIndianNumber(villages) + '</span>',
                                chart.plotLeft + chart.plotWidth / 2,
                                chart.plotTop + chart.plotHeight / 2 + 6
                            )
                            .css({ color: '#1a1d26', fontSize: '12px', fontWeight: '500', textAlign: 'center' })
                            .attr({ align: 'center' })
                            .add();
                        }
                    }
                },
                title: { text: null },
                plotOptions: {
                    pie: {
                        innerSize: '65%',
                        borderWidth: 0,
                        dataLabels: {
                            enabled: true,
                            format: '{point.name}',
                            style: { fontWeight: '600', fontSize: '12px', color: '#374151' }
                        },
                        showInLegend: true
                    }
                },
                series: [{ data: chartData }]
            }));

        },
        error: function (xhr, status, error) {
            hideLoader();
            console.error("Error fetching data: " + error);
            alert("Failed to fetch dashboard data. Please try again later.");
        }
    });
});
