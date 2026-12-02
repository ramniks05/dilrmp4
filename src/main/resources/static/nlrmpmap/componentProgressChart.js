function fetchStateData() {
    var stateSelect = document.getElementById("stateId");
    if (!stateSelect) {
        return;
    }
    var stateId = stateSelect.value;
    var stateResponse = null;
    var extraComponents = [];
    var pending = 2;

    function finish() {
        pending -= 1;
        if (pending > 0) {
            return;
        }
        renderStateColumnChart(stateResponse, extraComponents);
        $("#wait").css("display", "none");
    }

    $.ajax({
        url: "/getStateData",
        type: "GET",
        data: { stateId: stateId },
        dataType: "json",
        beforeSend: function() {
            $("#wait").css("display", "block");
        },
        success: function(response) {
            stateResponse = response;
            finish();
        },
        error: function(xhr, status, error) {
            console.error("Error fetching data:", error);
            finish();
        }
    });

    $.ajax({
        url: "/getStateComponentCharts",
        type: "GET",
        data: { stateId: stateId },
        dataType: "json",
        success: function(data) {
            extraComponents = data.components || [];
            finish();
        },
        error: function(xhr, status, error) {
            console.error("Error fetching new component charts:", error);
            finish();
        }
    });
}

function renderStateColumnChart(response, extraComponents) {
    if (!Array.isArray(response) || response.length === 0) {
        console.error("Invalid or empty data format received:", response);
        return;
    }

    var stateData = response[0];
    var stateName = stateData.name;
    var fields = [
        {name: 'RoR Computerized', value: stateData.rorComputerized || 0, percentage: Number((stateData.rorComputerizedPercent || 0).toFixed(2))},
        {name: 'Digitized Mapsheets/FMBs/Tippans', value: stateData.totalDigitizedMapsFmbTippans || 0, percentage: Number((stateData.digitizedMapsFmbTippansPercent || 0).toFixed(2))},
        {name: 'MRR Completed (Out of Sanctioned)', value: stateData.mrrSanctioned || 0, percentage: Number((stateData.mrrCompletedOutOfTotalSanctionedPercent || 0).toFixed(2))},
        {name: 'Survey/Resurvey Completed',
            value: stateData.villagesDroneFlyingCompleted || 0,
            percentage: stateData.totalVillage && stateData.totalVillage > 0
                ? Number((stateData.villagesDroneFlyingCompleted * 100 / stateData.totalVillage).toFixed(2))
                : 0},
        {name: 'Computerized/Online Revenue Courts', value: stateData.revenueCourtsComputerized || 0, percentage: Number((stateData.totalRevenueCourtsPercent || 0).toFixed(2))},
        {name: 'Aadhaar Linked With RoR', value: stateData.villagesWith100PercentRorLinkedAadhaar || 0, percentage: Number((stateData.villagesWith100PercentRorLinkedAadhaarPercent || 0).toFixed(2))},
        {name: 'SROs Computerized', value: stateData.totalSro || 0, percentage: Number((stateData.sroComputerizedPercent || 0).toFixed(2))},
        {name: 'CLR Completed', value: stateData.villagesComputerizationCompleted || 0, percentage: Number((stateData.villagesComputerizationCompletedPercent || 0).toFixed(2))},
        {name: 'ULPIN assigned (No. of Villages)', value: stateData.villagesWithUlipn || 0, percentage: Number((stateData.villagesWithUlipnPercent || 0).toFixed(2))},
        {name: 'ULPIN assigned (No. of Land Parcels)', value: stateData.landParcelsWithUlipn || 0, percentage: Number((stateData.landParcelsWithUlipnPercent || 0).toFixed(2))}
    ];
    (extraComponents || []).forEach(function(component) {
        fields.push({
            name: component.name,
            value: component.value || 0,
            percentage: Number(Number(component.percentage || 0).toFixed(2))
        });
    });
    fields.sort(function(a, b) { return b.percentage - a.percentage; });

    var colors = ['#FF6384', '#36A2EB', '#FFCE56', '#9FE2BF', '#40E0D0', '#FF8C00', '#32CD32', '#8A2BE2', '#FF69B4', '#20B2AA', '#6A5ACD', '#CD5C5C', '#2E8B57'];

    Highcharts.chart('stateColumnChart', {
        chart: { type: 'column' },
        title: { text: 'Physical Components Progress Report ( ' + stateName + ' )' },
        xAxis: {
            categories: fields.map(function(field) {
                var label = field.name.replace('(New)', '<span style="color:#FF0000;">(New)</span>');
                return '<b>' + label + '</b>';
            }),
            labels: {
                useHTML: true,
                style: { fontSize: '12px', fontFamily: 'Arial, sans-serif', color: '#333' }
            }
        },
        yAxis: { min: 0, title: { text: 'Percentage' } },
        tooltip: {
            formatter: function () {
                return '<b>' + this.point.name + ':</b> ' + formatIndianNumber(this.point.value) + ' (' + this.point.y.toFixed(2) + '%)';
            }
        },
        plotOptions: {
            column: {
                dataLabels: {
                    enabled: true,
                    formatter: function() {
                        return '<b>' + (Number(this.y) || 0).toFixed(2) + '%</b>';
                    },
                    style: { fontSize: '14px', fontWeight: 'bold', color: '#333' }
                }
            }
        },
        series: [{
            name: stateName,
            data: fields.map(function(field, index) {
                return {
                    name: field.name,
                    y: field.percentage || 0,
                    value: field.value,
                    color: colors[index]
                };
            })
        }]
    });
}
